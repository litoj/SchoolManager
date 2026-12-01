package cz.litoj.schlmgr.integration.ui.viewmodel

import androidx.room.Room
import cz.litoj.schlmgr.app.GlobalDependencies
import cz.litoj.schlmgr.data.GraphQueries
import cz.litoj.schlmgr.data.db.DbItem
import cz.litoj.schlmgr.data.db.ItemDatabase
import cz.litoj.schlmgr.data.db.ItemKind
import cz.litoj.schlmgr.ui.search.Criterion
import cz.litoj.schlmgr.ui.search.CriterionValue
import cz.litoj.schlmgr.ui.search.FilterOperator
import cz.litoj.schlmgr.ui.search.SearchTag
import cz.litoj.schlmgr.ui.viewmodel.InfoBar
import cz.litoj.schlmgr.support.TestExplorerViewModel
import cz.litoj.schlmgr.support.wordRows
import cz.litoj.schlmgr.ui.search.SearchQuery
import cz.litoj.schlmgr.ui.viewmodel.ItemRow
import cz.litoj.schlmgr.ui.viewmodel.NavigationHistory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * - back onto a stacked search restores its scroll independently of the browse list.
 * - a new query starts at the top.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SearchScrollRestoreTest {

	private class RecordingVm(history: NavigationHistory, graphs: GraphQueries? = null) :
		TestExplorerViewModel(history, graphs) {
		val contents = ArrayList<DbItem?>()
		override fun setContent(container: DbItem?, pulseItemId: Int?) {
			contents.add(container)
		}

		fun navigate(path: MutableList<DbItem>) = openChain(path)
	}

	private var db: ItemDatabase? = null

	@Before
	fun setUp() {
		GlobalDependencies.appContext = RuntimeEnvironment.getApplication()
	}

	@After
	fun tearDown() {
		db?.close()
	}

	private fun runSearch(
		vm: RecordingVm, text: String, kind: ItemKind, marked: Int, hits: List<ItemRow>,
	) {
		vm.load(List(4) { index ->
			ItemRow(DbItem(id = index + 1, name = "b$index", description = "", type = ItemKind.WORD),
				null, index + 1)
		})
		repeat(marked) { vm.setSelected(vm.items()[it], true) }
		vm.onQueryChange(text)
		vm.applyFilter(Criterion(SearchTag.TYPE, FilterOperator.IS, CriterionValue.Kind(kind)))
		runBlocking {
			val rows = Channel<ItemRow>(Channel.UNLIMITED)
			hits.forEach { rows.trySend(it) }
			rows.close()
			vm.run.drainBatches(rows)
		}
	}

	private fun assertSearch(
		vm: RecordingVm, hits: List<ItemRow>, index: Int, offset: Int,
		text: String, kind: ItemKind, marked: Int,
	) {
		assertEquals(hits, vm.listState.value.items)
		assertEquals(index, vm.listState.value.anchor?.index)
		assertEquals(offset, vm.listState.value.anchor?.offset)
		assertEquals(text, vm.query.value)
		val criterion = vm.searchQuery().criteria.single().value as CriterionValue.Kind
		assertEquals(kind, criterion.value)
		assertEquals(marked, (vm.state.value.info as InfoBar.Search).selected)
	}

	private fun stackedSearch(vm: RecordingVm): List<ItemRow> {
		val hits = wordRows(3)
		vm.history.hop(null)
		vm.load(hits, isSearch = true)
		return hits
	}

	@Test
	fun `back onto a stacked search restores its own scroll`() {
		val vm = RecordingVm(NavigationHistory())
		val hits = stackedSearch(vm)
		vm.onScrollPosition(2, 60)
		val container = DbItem(id = 7, name = "c", description = "", type = ItemKind.CHAPTER)
		vm.navigate(mutableListOf(container))
		vm.load(wordRows(2))
		vm.onScrollPosition(1, 20)
		vm.contents.clear()

		vm.changedPath(1)

		assertEquals("the filtered rows return", hits, vm.listState.value.items)
		assertEquals(2, vm.listState.value.anchor?.index)
		assertEquals(60, vm.listState.value.anchor?.offset)
		assertEquals("no browse reload runs", emptyList<DbItem?>(), vm.contents)
	}

	@Test
	fun `back through nested searches restores each complete session`() {
		db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), ItemDatabase::class.java)
			.allowMainThreadQueries().build()
		val vm = RecordingVm(NavigationHistory(), GraphQueries(db!!))
		val first = wordRows(3)
		val second = wordRows(2)
		val container = DbItem(id = 7, name = "c", description = "", type = ItemKind.CHAPTER)
		val deeper = DbItem(id = 8, name = "d", description = "", type = ItemKind.CHAPTER)

		runSearch(vm, "first", ItemKind.NOTE, marked = 1, first)
		vm.onScrollPosition(2, 60)
		vm.navigate(mutableListOf(container))
		runSearch(vm, "second", ItemKind.CHAPTER, marked = 2, second)
		vm.onScrollPosition(1, 20)
		vm.navigate(mutableListOf(container, deeper))

		vm.changedPath(1)
		assertSearch(vm, second, 1, 20, "second", ItemKind.CHAPTER, marked = 2)
		vm.changedPath(1)
		vm.changedPath(1)
		assertSearch(vm, first, 2, 60, "first", ItemKind.NOTE, marked = 1)
	}

	@Test
	fun `a new query starts at the top instead of the old search position`() {
		val vm = RecordingVm(NavigationHistory())
		stackedSearch(vm)
		vm.onScrollPosition(2, 60)
		val firstAnchor = vm.listState.value.anchor

		vm.submitSearch(SearchQuery(text = "fresh"))

		assertEquals(0, vm.listState.value.anchor?.index)
		assertEquals(0, vm.listState.value.anchor?.offset)
		assertNotEquals("a top return still lands", firstAnchor, vm.listState.value.anchor)
	}
}
