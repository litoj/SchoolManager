package cz.litoj.schlmgr.integration.ui.screen.subjects

import android.net.Uri
import cz.litoj.schlmgr.app.GlobalDependencies
import cz.litoj.schlmgr.app.Settings
import cz.litoj.schlmgr.app.Startup
import cz.litoj.schlmgr.data.db.DbItem
import cz.litoj.schlmgr.data.db.ItemKind
import cz.litoj.schlmgr.data.transfer.ExportDestination
import cz.litoj.schlmgr.data.transfer.ExportFormat
import cz.litoj.schlmgr.ui.popup.Dialogs
import cz.litoj.schlmgr.ui.popup.ExportPopup
import cz.litoj.schlmgr.ui.screen.subjects.MainExplorerViewModel
import cz.litoj.schlmgr.ui.screen.subjects.SubjectsTransfer
import cz.litoj.schlmgr.ui.viewmodel.ItemRow
import java.io.ByteArrayInputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SubjectsTransferTest {

	private lateinit var settings: Settings

	@Before
	fun setUp() {
		GlobalDependencies.appContext = RuntimeEnvironment.getApplication()
		settings = Settings(RuntimeEnvironment.getApplication())
	}

	@After
	fun tearDown() {
		Dialogs.clear()
	}

	private class Host : SubjectsTransfer.Host {
		private val rows = listOf(
			ItemRow(DbItem(name = "A", description = "", type = ItemKind.CHAPTER), null, 1),
		)
		val requests = mutableListOf<MainExplorerViewModel.Request>()
		val completed = CountDownLatch(1)
		val destinations = mutableListOf<DbItem?>()
		private val pending = ArrayDeque<Runnable>()
		private var defer = false

		init {
			rows.forEach { it.select(true) }
		}

		override val ctx get() = GlobalDependencies.appContext
		override var path = emptyList<DbItem>()
		override val searching = false
		override fun items() = rows
		override fun emitRequest(request: MainExplorerViewModel.Request) { requests += request }
		override fun clearSelection() = rows.forEach { it.select(false) }
		override fun refreshInfo() {}
		override fun requestScrollToBottom() {}

		override fun postToUi(work: Runnable) {
			if (defer) pending += work else work.run()
		}

		override fun reloadContent() {
			completed.countDown()
		}

		override fun setContent(container: DbItem?) {
			destinations += container
			completed.countDown()
		}

		fun deferPosts() {
			defer = true
		}

		fun runPending() {
			defer = false
			while (pending.isNotEmpty()) pending.removeFirst().run()
		}
	}

	private data class Started(
		val destination: ExportDestination,
		val format: ExportFormat,
		val rows: List<DbItem>,
	)

	private val started = mutableListOf<Started>()

	private fun transfer(host: Host): SubjectsTransfer =
		SubjectsTransfer(CoroutineScope(Dispatchers.Unconfined), Dispatchers.Unconfined, host, settings) {
			_, _, destination, format, selected, _ ->
			started += Started(destination, format, selected())
		}

	private fun sheetAfterSelectionClears(transfer: SubjectsTransfer, host: Host): ExportPopup {
		transfer.openExportSheet()
		host.clearSelection()
		return Dialogs.stack.value.filterIsInstance<ExportPopup>().single()
	}

	@Test
	fun `share exports the rows selected before the sheet opened`() {
		val host = Host()
		val transfer = transfer(host)

		sheetAfterSelectionClears(transfer, host).pickShare()

		assertEquals(1, started.size)
		assertEquals(listOf("A"), started.single().rows.map { it.name })
		assertEquals(ExportFormat.WORD, started.single().format)
		assertEquals(ExportDestination.Share("A.txt"), started.single().destination)
	}

	@Test
	fun `save uses the same rows after the document pick`() {
		val host = Host()
		val transfer = transfer(host)

		sheetAfterSelectionClears(transfer, host).pickSave()
		assertEquals(
			listOf(MainExplorerViewModel.Request.PickWordExport("A.txt")), host.requests)

		val uri = Uri.parse("content://schlmgr.test/export")
		transfer.onWordTargetPicked(uri)

		assertEquals(1, started.size)
		assertEquals(listOf("A"), started.single().rows.map { it.name })
		assertEquals(ExportDestination.Document(uri), started.single().destination)
	}

	@Test
	fun `a root import completion does not replace a newly opened location`() {
		Startup.init(RuntimeEnvironment.getApplication())
		val uri = Uri.parse("content://schlmgr.test/import-root.txt")
		val bytes = "Imported { word;translation }".toByteArray()
		shadowOf(RuntimeEnvironment.getApplication().contentResolver)
			.registerInputStream(uri, ByteArrayInputStream(bytes))
		val host = Host()
		val transfer = transfer(host)
		host.deferPosts()
		transfer.onAnyFilePicked(uri)
		val subject = DbItem(id = 7, name = "Other", description = "", type = ItemKind.CHAPTER)
		host.path = listOf(subject)

		host.runPending()

		assertTrue("the import completion arrived", host.completed.await(5, TimeUnit.SECONDS))
		assertTrue("no root landing replaced the open location", host.destinations.none { it == null })
	}
}
