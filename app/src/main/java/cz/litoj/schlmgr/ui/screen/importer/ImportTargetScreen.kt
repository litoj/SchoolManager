package cz.litoj.schlmgr.ui.screen.importer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import cz.litoj.schlmgr.R
import cz.litoj.schlmgr.app.Settings
import cz.litoj.schlmgr.app.UserMessages
import cz.litoj.schlmgr.ui.component.ActionStripHeight
import cz.litoj.schlmgr.ui.component.ExplorerPasteHeader
import cz.litoj.schlmgr.ui.component.ExplorerScaffold
import cz.litoj.schlmgr.ui.component.ItemListCallbacks
import cz.litoj.schlmgr.ui.component.PasteActionBar
import cz.litoj.schlmgr.ui.popup.MessagePopup
import cz.litoj.schlmgr.ui.shell.ExplorerBackHandler
import cz.litoj.schlmgr.ui.shell.editFilter
import cz.litoj.schlmgr.ui.shell.headerShadow
import cz.litoj.schlmgr.ui.shell.MessageSnackbarHost
import cz.litoj.schlmgr.ui.shell.messageSnackbarHost

/**
 * The external-share paste screen: the explorer picks the target, the always-visible bar acts.
 * - the file URI stays with the view model, so the activity only starts and finishes it.
 * - a success opens the single top-level target and returns its path at once.
 * - it carries the explorer search, sort and filter, while its rows stay plain.
 */
@Composable
fun ImportTargetScreen(
	viewModel: ImportTargetViewModel,
	settings: Settings,
	userMessages: UserMessages,
	onExit: () -> Unit,
	onDone: (ImportTargetViewModel.Request.OpenDestination) -> Unit,
) {
	val state by viewModel.state.collectAsStateWithLifecycle()
	val listState by viewModel.listState.collectAsStateWithLifecycle()
	val target by viewModel.targetState.collectAsStateWithLifecycle()
	val snackbar = messageSnackbarHost(userMessages)
	val scrollState = rememberLazyListState()
	val lifecycle = LocalLifecycleOwner.current.lifecycle
	LaunchedEffect(viewModel, lifecycle) {
		lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
			viewModel.requests.collect { request ->
				when (request) {
					ImportTargetViewModel.Request.Cancel -> onExit()
					is ImportTargetViewModel.Request.OpenDestination -> onDone(request)
				}
			}
		}
	}
	BackHandler(target.busy) {}
	ExplorerBackHandler(viewModel, onExitApp = onExit, enabled = !target.busy)

	Box(Modifier.fillMaxSize().navigationBarsPadding()) {
		Column(Modifier.fillMaxSize()) {
			ExplorerPasteHeader(
				viewModel = viewModel,
				settings = settings,
				userMessages = userMessages,
				title = state.breadcrumbs.lastOrNull() ?: stringResource(R.string.menu_objects),
				onCancel = viewModel::cancelImport,
				enabled = !target.busy,
				blockedReason = if (target.busy) R.string.unavailable_import_busy else 0,
			)
			ExplorerScaffold(
				state = state,
				listState = listState,
				onBreadcrumbClick = { if (!target.busy) viewModel.breadcrumbClick(it) },
				onInfoClick = viewModel::toggleInfoExpanded,
				onFilterEdit = { editFilter(viewModel, it) },
				onFilterDrop = viewModel::dropFilter,
				onParentClick = { if (!target.busy) viewModel.onBackRequested() },
				callbacks = importCallbacks(viewModel, target.busy),
				onSibling = { if (!target.busy) viewModel.openSibling(it) },
				scrollState = scrollState,
				onScrollPosition = viewModel::onScrollPosition,
				statusLine = stringResource(R.string.paste_status_import, target.fileName),
				modifier = Modifier.weight(1f).headerShadow(),
			) {
				val blockedReason = if (target.busy) R.string.unavailable_import_busy else 0
				PasteActionBar(
					onCancel = viewModel::cancelImport,
					onPaste = viewModel::importNow,
					blockedReason = blockedReason,
					userMessages = userMessages,
					pasteLabel = R.string.import_here,
					pasteIcon = R.drawable.ic_download,
					cancelBlockedReason = blockedReason,
				)
			}
		}
		// the snackbar sits above the action strip.
		MessageSnackbarHost(
			hostState = snackbar,
			modifier = Modifier
				.align(Alignment.BottomCenter)
				.padding(bottom = ActionStripHeight),
		)
	}
}

/** The mover rows navigate like armed paste rows, while a busy import keeps the target. */
private fun importCallbacks(viewModel: ImportTargetViewModel, busy: Boolean): ItemListCallbacks =
	ItemListCallbacks(
		onItemClick = { index -> if (!busy) viewModel.onItemClick(viewModel.rowAt(index)) },
		onItemDoubleTap = { if (!busy) viewModel.onItemDoubleTap() },
		onInfo = { index -> viewModel.rowAt(index)?.let { MessagePopup(it.description) } },
		onInnerInfo = { _, line -> MessagePopup(line.description) },
		onTopPull = { !busy && viewModel.openSearchField() },
		onTopPullReversed = viewModel::closeSearchField,
	)
