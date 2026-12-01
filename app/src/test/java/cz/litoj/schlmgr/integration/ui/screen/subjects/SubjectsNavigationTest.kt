package cz.litoj.schlmgr.integration.ui.screen.subjects

import androidx.room.Room
import cz.litoj.schlmgr.app.GlobalDependencies
import cz.litoj.schlmgr.data.GraphQueries
import cz.litoj.schlmgr.data.ItemRepository
import cz.litoj.schlmgr.data.db.DbItem
import cz.litoj.schlmgr.data.db.ItemDatabase
import cz.litoj.schlmgr.ui.screen.subjects.MainExplorerViewModel
import cz.litoj.schlmgr.ui.screen.subjects.SubjectsNavigation
import cz.litoj.schlmgr.ui.viewmodel.ItemRow
import cz.litoj.schlmgr.ui.viewmodel.NavigationHistory
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SubjectsNavigationTest {

	private class Host(private val history: NavigationHistory) : SubjectsNavigation.Host {
		override val path get() = history.path
		override var searching = true
		var session = 0
		val landings = mutableListOf<List<DbItem>>()
		val posted = CountDownLatch(1)
		val requests = mutableListOf<MainExplorerViewModel.Request>()

		override fun selectionCount() = 0
		override fun searchGeneration() = session
		override val pasteArmed = false
		override fun items(): List<ItemRow> = emptyList()
		override fun emitRequest(request: MainExplorerViewModel.Request) { requests += request }
		override fun postToUi(work: Runnable) {
			posted.countDown()
			work.run()
		}
		override fun clearSelection() {}
		override fun reloadContent() {}
		override fun refreshInfo() {}
		override fun openChain(path: MutableList<DbItem>, pulseItemId: Int?) {
			landings += path.toList()
		}
	}

	@Test
	fun `go to ignores its read after its search session ends`() {
		GlobalDependencies.appContext = RuntimeEnvironment.getApplication()
		val db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), ItemDatabase::class.java)
			.allowMainThreadQueries().build()
		ItemRepository.initForTest(db)
		ItemRepository.ensureRoot()
		val subject = ItemRepository.createSubject("S", null)
		val chapter = ItemRepository.createChapter(subject.id, "c", null)
		val word = ItemRepository.createWord(chapter.id, "w", null, listOf("t" to null))
		val graphs = GraphQueries(db)
		assertEquals(listOf(chapter.id), runBlocking { graphs.parentIds(word.id) })
		assertEquals(listOf(subject, chapter), runBlocking { graphs.pathTo(chapter.id) })

		for (stillSearching in listOf(false, true)) {
			val executor = Executors.newSingleThreadExecutor()
			val started = CountDownLatch(1)
			val release = CountDownLatch(1)
			executor.execute { started.countDown(); release.await() }
			val io = executor.asCoroutineDispatcher()
			val history = NavigationHistory()
			history.hop(subject)
			val host = Host(history)
			val navigation = SubjectsNavigation(
				CoroutineScope(Dispatchers.Unconfined), io, history, host, graphs)
			navigation.goToSelectedHit(ItemRow(word, chapter.id, 1))
			assertTrue(started.await(1, TimeUnit.SECONDS))

			host.session++
			host.searching = stillSearching
			release.countDown()
			host.posted.await(1, TimeUnit.SECONDS)
			executor.shutdown()
			assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS))
			assertTrue("stale navigation landed with searching=$stillSearching", host.landings.isEmpty())
		}
		db.close()
		ItemRepository.resetForTest()
	}
}
