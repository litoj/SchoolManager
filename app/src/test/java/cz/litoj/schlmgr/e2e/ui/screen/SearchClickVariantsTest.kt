package cz.litoj.schlmgr.e2e.ui.screen

import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.room.Room
import cz.litoj.schlmgr.app.AppDependencies
import cz.litoj.schlmgr.app.GlobalDependencies
import cz.litoj.schlmgr.data.ItemRepository
import cz.litoj.schlmgr.data.db.ItemDatabase
import cz.litoj.schlmgr.support.setRowOptions
import cz.litoj.schlmgr.ui.screen.subjects.MainExplorerViewModel
import cz.litoj.schlmgr.ui.screen.subjects.SubjectsScreen
import cz.litoj.schlmgr.ui.viewmodel.ItemRow
import cz.litoj.schlmgr.ui.viewmodel.NavigationHistory
import kotlinx.coroutines.Dispatchers
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * - all variants flip the row in place and never reload the list.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SearchClickVariantsTest {

	@get:Rule
	val rule = createComposeRule()

	private lateinit var db: ItemDatabase
	private lateinit var dependencies: AppDependencies

	/** The tap pins run from the word side, the default flip carries its own pins. */
	private val searchDefFlipWas = ItemRow.searchDefFlip

	@Before
	fun setUp() {
		setRowOptions(searchDefFlip = false)
		db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), ItemDatabase::class.java)
			.allowMainThreadQueries()
			.build()
		dependencies = AppDependencies(RuntimeEnvironment.getApplication(), db)
		ItemRepository.initForTest(db)
		ItemRepository.ensureRoot()
		GlobalDependencies.appContext = RuntimeEnvironment.getApplication()
		val a = ItemRepository.createSubject("A", null)
		val c1 = ItemRepository.createChapter(a.id, "c1", null)
		ItemRepository.createWord(c1.id, "xyz", null, listOf("t1" to null))
	}

	@After
	fun tearDown() {
		db.close()
		ItemRepository.resetForTest()
		setRowOptions(searchDefFlip = searchDefFlipWas)
	}

	private fun searchedWords(): MainExplorerViewModel {
		val a = ItemRepository.subjects().single()
		val c1 = ItemRepository.children(a.id).single()
		ItemRepository.createWord(c1.id, "xy2", null, listOf("t2" to null))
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
		rule.runOnIdle { model.openSearchField() }
		rule.runOnIdle { model.onQuerySubmit("xy") }
		rule.waitForIdle()
		return model
	}

	private fun center(text: String): Offset {
		val bounds = rule.onNodeWithText(text).getUnclippedBoundsInRoot()
		return with(rule.density) {
			Offset((bounds.left + (bounds.right - bounds.left) / 2).toPx(),
				(bounds.top + (bounds.bottom - bounds.top) / 2).toPx())
		}
	}

	@Test
	fun `double click - the taps of the empty part close a double too`() {
		// one more matching word, so a single-row flip must not satisfy the assertion
		val a = ItemRepository.subjects().single()
		val c1 = ItemRepository.children(a.id).single()
		ItemRepository.createWord(c1.id, "xy2", null, listOf("t2" to null))
		ItemRepository.createWord(c1.id, "xy3", null, listOf("t3" to null))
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
		rule.runOnIdle { model.openSearchField() }
		rule.runOnIdle { model.onQuerySubmit("xy") }
		rule.waitForIdle()
		rule.onNodeWithText("xyz").assertExists()

		// two single taps flip two rows, the places sit apart so no double forms
		rule.onNodeWithText("xyz").performClick()
		rule.waitForIdle()
		rule.onNodeWithText("xy2").performClick()
		rule.waitForIdle()

		// both taps land on the empty part below the rows, no row sits under them
		val last = rule.onNodeWithText("xy3").getUnclippedBoundsInRoot()
		val below = with(rule.density) {
			Offset((last.left + 50.dp).toPx(), (last.bottom + 50.dp).toPx())
		}
		rule.onRoot().performTouchInput {
			down(below)
			advanceEventTime(60)
			up()
			advanceEventTime(80)
			down(below)
			advanceEventTime(60)
			up()
		}
		rule.waitForIdle()
		rule.runOnIdle {
			// the list took both taps of the double, no row sat under either of them
			assertTrue("the double over the empty part reached the list",
				model.items().none { it.flipped })
		}
	}

	@Test
	fun `double click - the flip of the first tap moves the rows, the place holds`() {
		// one more matching word, so a single-row flip must not satisfy the assertion
		val a = ItemRepository.subjects().single()
		val c1 = ItemRepository.children(a.id).single()
		// the tall description makes the plain row tall, the flip to one
		// translation line shrinks it and pulls the row below over the tap
		ItemRepository.createWord(c1.id, "xyz", "a description\nover three\nlines", listOf("t1" to null))
		ItemRepository.createWord(c1.id, "xy2", null, listOf("t2" to null))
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
		rule.runOnIdle { model.openSearchField() }
		rule.runOnIdle { model.onQuerySubmit("xy") }
		rule.waitForIdle()

		// both taps land at the bottom of the tall row, under the name line
		val tall = rule.onNodeWithText("a description", substring = true).getUnclippedBoundsInRoot()
		val low = with(rule.density) {
			Offset((tall.left + 50.dp).toPx(), (tall.bottom - 5.dp).toPx())
		}
		rule.onRoot().performTouchInput {
			down(low)
			advanceEventTime(60)
			up()
			advanceEventTime(80)
			down(low)
			advanceEventTime(60)
			up()
		}
		rule.waitForIdle()
		rule.runOnIdle {
			assertEquals("the double closed over the moved rows, a tie keeps the word side",
				listOf("xyz", "xy2"), model.items().map { it.toShow })
		}
	}

	@Test
	fun `a swipe followed by a tap is not a double click`() {
		val model = searchedWords()
		val at = center("xyz")

		rule.onRoot().performTouchInput {
			down(at)
			moveTo(at + Offset(0f, 100f))
			up()
			advanceEventTime(60)
			down(at)
			up()
		}
		rule.waitForIdle()

		assertEquals(listOf(true, false), model.items().map { it.flipped })
	}

	@Test
	fun `a second long press selects instead of closing a double click`() {
		val model = searchedWords()
		val at = center("xyz")
		rule.onRoot().performTouchInput {
			down(at)
			advanceEventTime(60)
			up()
			advanceEventTime(60)
			down(at)
			advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
		}
		rule.mainClock.advanceTimeBy(1000)
		rule.onRoot().performTouchInput { up() }
		rule.waitForIdle()

		assertEquals(listOf(true, false), model.items().map { it.flipped })
		assertTrue("the hold started selection", model.listState.value.selectionActive)
	}
}
