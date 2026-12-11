package cz.litoj.schlmgr.e2e.ui.screen

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.room.Room
import cz.litoj.schlmgr.app.AppDependencies
import cz.litoj.schlmgr.app.GlobalDependencies
import cz.litoj.schlmgr.data.ItemRepository
import cz.litoj.schlmgr.data.db.ItemDatabase
import cz.litoj.schlmgr.ui.component.RowIconTag
import cz.litoj.schlmgr.ui.component.RowPositionTag
import cz.litoj.schlmgr.ui.component.RowReactMargin
import cz.litoj.schlmgr.ui.screen.picker.PickerScreen
import cz.litoj.schlmgr.ui.screen.picker.PickerViewModel
import cz.litoj.schlmgr.ui.screen.subjects.MainExplorerViewModel
import cz.litoj.schlmgr.ui.screen.subjects.SubjectsScreen
import cz.litoj.schlmgr.ui.viewmodel.NavigationHistory
import kotlinx.coroutines.Dispatchers
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * The position number of a row marks it wherever the list selects or gathers.
 * - a browse number tap starts a selection, and the picker number toggles its pick.
 * - the type icon keeps only the row's default tap.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PositionSelectTest {

	@get:Rule
	val rule = createComposeRule()

	private lateinit var db: ItemDatabase
	private lateinit var dependencies: AppDependencies

	@Before
	fun setUp() {
		db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), ItemDatabase::class.java)
			.allowMainThreadQueries()
			.setQueryExecutor(Runnable::run)
			.setTransactionExecutor(Runnable::run)
			.build()
		dependencies = AppDependencies(RuntimeEnvironment.getApplication(), db)
		RowReactMargin.setMargin(dependencies.settings, 0)
		ItemRepository.initForTest(db)
		ItemRepository.ensureRoot()
		GlobalDependencies.appContext = RuntimeEnvironment.getApplication()
		val a = ItemRepository.createSubject("A", null)
		val c1 = ItemRepository.createChapter(a.id, "c1", null)
		ItemRepository.createWord(c1.id, "xyz", null, listOf("t1" to null))
		ItemRepository.createWord(c1.id, "w2", null, listOf("t2" to null))
	}

	@After
	fun tearDown() {
		RowReactMargin.setMargin(dependencies.settings, 0)
		db.close()
		ItemRepository.resetForTest()
	}

	@Test
	fun `picker - the number picks the row, the row tap still flips the word`() {
		val model = PickerViewModel(
			NavigationHistory(), Dispatchers.Unconfined,
			graphs = dependencies.graphQueries,
			transfer = dependencies.itemTransfer,
			userMessages = dependencies.userMessages,
		)
		rule.setContent { PickerScreen(model, dependencies.settings, dependencies.userMessages, {}) }
		rule.waitForIdle()
		rule.onNodeWithText("A").performClick()
		rule.waitForIdle()
		rule.onNodeWithText("c1").performClick()
		rule.waitForIdle()

		// the default flip shows translations, so the row reads its translation
		rule.onNodeWithText("t1").performClick()
		rule.waitForIdle()
		// the unflipped row shows the word, so its number leads the row
		rule.onAllNodesWithTag(RowPositionTag, useUnmergedTree = true)[0].performClick()
		rule.waitForIdle()
		rule.runOnIdle {
			assertFalse("the row tap unflipped the word",
				model.items().single { it.item.name == "xyz" }.flipped)
			assertTrue("the number picked the word",
				model.items().single { it.item.name == "xyz" }.batched)
		}
	}

	@Test
	fun `picker - the type icon flips the word and never picks it`() {
		val model = PickerViewModel(
			NavigationHistory(), Dispatchers.Unconfined,
			graphs = dependencies.graphQueries,
			transfer = dependencies.itemTransfer,
			userMessages = dependencies.userMessages,
		)
		rule.setContent { PickerScreen(model, dependencies.settings, dependencies.userMessages, {}) }
		rule.waitForIdle()
		rule.onNodeWithText("A").performClick()
		rule.waitForIdle()
		rule.onNodeWithText("c1").performClick()
		rule.waitForIdle()
		rule.onNodeWithText("t1").performClick()
		rule.waitForIdle()

		rule.onAllNodesWithTag(RowIconTag, useUnmergedTree = true)[0].performClick()
		rule.waitForIdle()

		rule.runOnIdle {
			assertTrue("the icon tap runs the row flip",
				model.items().single { it.item.name == "xyz" }.flipped)
			assertFalse("the icon tap never picks the word",
				model.items().single { it.item.name == "xyz" }.batched)
		}
	}

	@Test
	fun `picker - a full margin lets the type icon pick the row`() {
		RowReactMargin.setMargin(dependencies.settings, 100)
		val model = PickerViewModel(
			NavigationHistory(), Dispatchers.Unconfined,
			graphs = dependencies.graphQueries,
			transfer = dependencies.itemTransfer,
			userMessages = dependencies.userMessages,
		)
		rule.setContent { PickerScreen(model, dependencies.settings, dependencies.userMessages, {}) }
		rule.waitForIdle()
		rule.onNodeWithText("A").performClick()
		rule.waitForIdle()
		rule.onNodeWithText("c1").performClick()
		rule.waitForIdle()

		rule.onAllNodesWithTag(RowIconTag, useUnmergedTree = true)[0].performClick()
		rule.waitForIdle()

		rule.runOnIdle {
			assertTrue("the icon center lies in the react spot",
				model.items().single { it.item.name == "xyz" }.batched)
			assertTrue("the react spot never flips the word",
				model.items().single { it.item.name == "xyz" }.flipped)
		}
	}

	@Test
	fun `browse - a number tap starts the selection`() {
		val model = MainExplorerViewModel(
			NavigationHistory(), Dispatchers.Unconfined,
			graphs = dependencies.graphQueries,
			editor = dependencies.itemEditor,
			itemTransferService = dependencies.itemTransfer,
			flipper = dependencies.flipper,
			settings = dependencies.settings,
			userMessages = dependencies.userMessages,
		)
		rule.setContent { SubjectsScreen(model, dependencies.settings, dependencies.userMessages, {}, {}, {}) }
		rule.waitForIdle()
		rule.onNodeWithText("A").performClick()
		rule.waitForIdle()
		rule.onNodeWithText("c1").performClick()
		rule.waitForIdle()

		rule.onAllNodesWithTag(RowPositionTag, useUnmergedTree = true)[1].performClick()
		rule.waitForIdle()

		rule.runOnIdle {
			assertTrue("the number tap starts the selection",
				model.items().single { it.item.name == "w2" }.selected)
			// the number marks, so the word keeps its shown side
			assertTrue("the number tap never flips the word",
				model.items().single { it.item.name == "w2" }.flipped)
		}
	}

	@Test
	fun `browse - a long press on the type icon starts the selection`() {
		val model = MainExplorerViewModel(
			NavigationHistory(), Dispatchers.Unconfined,
			graphs = dependencies.graphQueries,
			editor = dependencies.itemEditor,
			itemTransferService = dependencies.itemTransfer,
			flipper = dependencies.flipper,
			settings = dependencies.settings,
			userMessages = dependencies.userMessages,
		)
		rule.setContent { SubjectsScreen(model, dependencies.settings, dependencies.userMessages, {}, {}, {}) }
		rule.waitForIdle()
		rule.onNodeWithText("A").performClick()
		rule.waitForIdle()
		rule.onNodeWithText("c1").performClick()
		rule.waitForIdle()

		rule.onAllNodesWithTag(RowIconTag, useUnmergedTree = true)[1].performTouchInput {
			down(center)
			advanceEventTime(1_000)
			up()
		}
		rule.waitForIdle()
		rule.runOnIdle {
			assertTrue("the icon long press starts the selection",
				model.items().single { it.item.name == "w2" }.selected)
			assertTrue("the icon long press never flips the word",
				model.items().single { it.item.name == "w2" }.flipped)
		}
	}

	@Test
	fun `selection - a tap on the number toggles the row`() {
		val model = MainExplorerViewModel(
			NavigationHistory(), Dispatchers.Unconfined,
			graphs = dependencies.graphQueries,
			editor = dependencies.itemEditor,
			itemTransferService = dependencies.itemTransfer,
			flipper = dependencies.flipper,
			settings = dependencies.settings,
			userMessages = dependencies.userMessages,
		)
		rule.setContent { SubjectsScreen(model, dependencies.settings, dependencies.userMessages, {}, {}, {}) }
		rule.waitForIdle()
		rule.onNodeWithText("A").performClick()
		rule.waitForIdle()
		rule.onNodeWithText("c1").performClick()
		rule.waitForIdle()
		// a long-press starts the selection, the number then toggles the second word
		rule.onNodeWithText("t1").performTouchInput {
			down(center)
			advanceEventTime(1_000)
			up()
		}
		rule.waitForIdle()
		rule.onAllNodesWithTag(RowPositionTag, useUnmergedTree = true)[1].performClick()
		rule.waitForIdle()
		rule.runOnIdle {
			assertTrue("the row tap added the second word to the selection",
				model.items().single { it.item.name == "w2" }.selected)
			assertTrue("the first selection stays",
				model.items().single { it.item.name == "xyz" }.selected)
			// the number toggles, so the word keeps its side
			assertTrue("the number never flips during a selection",
				model.items().single { it.item.name == "w2" }.flipped)
		}
	}
}
