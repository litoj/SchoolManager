package cz.litoj.schlmgr.ui.screen.importer

import android.content.Context
import android.net.Uri
import androidx.lifecycle.viewModelScope
import cz.litoj.schlmgr.R
import cz.litoj.schlmgr.app.Settings
import cz.litoj.schlmgr.app.UserMessages.UiMessage
import cz.litoj.schlmgr.data.DataExchangeService
import cz.litoj.schlmgr.data.GraphQueries
import cz.litoj.schlmgr.data.db.DbItem
import cz.litoj.schlmgr.data.db.ItemKind
import cz.litoj.schlmgr.data.transfer.FileGateway
import cz.litoj.schlmgr.data.transfer.ImporterFactory
import cz.litoj.schlmgr.ui.viewmodel.ExplorerViewModel
import cz.litoj.schlmgr.ui.viewmodel.ItemRow
import cz.litoj.schlmgr.ui.viewmodel.NavigationHistory
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The import mover: the explorer chooses the target container and the worker lands the file.
 * - the bar stays visible, since every move needs a destination and an action.
 * - it runs as a picker host, so its rows stay plain and no gesture edits them.
 * - the picked file URI stays fixed for the screen, the provider name
 *   resolves once on io.
 */
class ImportTargetViewModel(
	private val fileUri: Uri,
	io: CoroutineDispatcher = Dispatchers.IO,
	private val appContext: Context? = null,
	nameOf: (Uri) -> String = {
		FileGateway.displayName(checkNotNull(appContext), it, "")
	},
	settings: Settings? = null,
	private val dataExchange: DataExchangeService? = null,
	graphs: GraphQueries? = null,
) : ExplorerViewModel<ImportTargetViewModel.Request>(
	NavigationHistory(), picker = true, io = io, settings = settings, graphs = graphs,
) {

	sealed interface Request {
		data object Cancel : Request
		data class OpenDestination(val path: List<Int>, val report: UiMessage.Text) : Request
	}

	/**
	 * The state of the mover bar and the resolved document name.
	 * - the name starts empty, the provider answer fills it.
	 */
	data class TargetState(
		val busy: Boolean = false,
		val fileName: String = "",
	)

	private val _targetState = MutableStateFlow(TargetState())
	val targetState: StateFlow<TargetState> = _targetState.asStateFlow()

	/** The path the main screen opens after a successful import. */
	private val targetPathIds: List<Int> get() = history.path.map { it.id }

	init {
		setContent(null)
		// the provider query never runs on the main thread
		viewModelScope.launch(io) { _targetState.update { it.copy(fileName = nameOf(fileUri)) } }
	}

	/** A busy mover keeps its target, otherwise every row follows the shared row intent. */
	override fun onItemClick(item: ItemRow?) {
		if (_targetState.value.busy) return
		super.onItemClick(item)
	}

	/** A running import keeps its list, so its search door mutes like the rows. */
	override val searchBlockedReason: Int
		get() = if (_targetState.value.busy) R.string.unavailable_import_busy
		else super.searchBlockedReason

	fun importNow() {
		if (_targetState.value.busy) return
		cancelPendingNavigation()
		_targetState.update { it.copy(busy = true) }
		viewModelScope.launch {
			val context = checkNotNull(appContext)
			val open = history.path.lastOrNull()
			val worker = withContext(io) {
				ImporterFactory.createPickedImport(
					context, ::postToUi, fileUri, _targetState.value.fileName,
					{ open }, { open == null },
					{ reloadAfterImport(null) },
					{ reloadAfterImport(open) },
					{
						reloadAfterImport(open)
						refreshInfo()
					},
					dataExchange = checkNotNull(dataExchange),
					graphs = checkNotNull(graphs),
				)
			}
			worker.onImported = { result, report ->
				postToUi {
					openSingleTop(result.topLevel)
					emitRequest(Request.OpenDestination(targetPathIds, report))
				}
			}
			// the mover imports one file only, so its fix re-runs the same import
			worker.onReimport = { importNow() }
			val thread = worker.start()
			withContext(io) { thread.join() }
			_targetState.update { it.copy(busy = false) }
		}
	}

	private fun postToUi(work: Runnable) {
		viewModelScope.launch { work.run() }
	}

	private fun reloadAfterImport(container: DbItem?) {
		requestScrollToBottom()
		setContent(container)
	}

	/** A file with one top-level container returns that imported container directly. */
	private fun openSingleTop(topLevel: List<DbItem>) {
		val item = topLevel.singleOrNull() ?: return
		if (item.type != ItemKind.CHAPTER) return
		history.hop(item)
		setContent(item)
		onChange()
		requestScrollToBottom()
	}

	/** The import is an armed paste until success or cancel closes the mover. */
	override fun pasteArmed() = true

	override fun cancelArmedMove(): Boolean {
		cancelImport()
		return true
	}

	fun cancelImport() {
		if (_targetState.value.busy) return
		emitRequest(Request.Cancel)
	}

	/** Leaving the mover does not exit the app, so one press is enough. */
	override fun registerExitPress() = false
}
