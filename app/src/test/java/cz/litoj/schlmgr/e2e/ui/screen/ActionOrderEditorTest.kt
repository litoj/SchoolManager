package cz.litoj.schlmgr.e2e.ui.screen

import android.os.Looper
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import cz.litoj.schlmgr.app.Settings
import cz.litoj.schlmgr.ui.screen.settings.SelectionBarEditor
import cz.litoj.schlmgr.ui.screen.settings.TopBarEditor
import cz.litoj.schlmgr.ui.viewmodel.ActionConfig
import cz.litoj.schlmgr.ui.viewmodel.ExplorerAction
import cz.litoj.schlmgr.ui.viewmodel.SelectionAction
import cz.litoj.schlmgr.ui.viewmodel.SettingsViewModel
import cz.litoj.schlmgr.ui.viewmodel.TopActionConfig
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Duration
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ActionOrderEditorTest {

	private class RecordingHaptics : HapticFeedback {
		val calls = mutableListOf<HapticFeedbackType>()
		override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
			calls += hapticFeedbackType
		}
	}

	@get:Rule
	val rule = createComposeRule()

	private lateinit var settings: Settings
	private lateinit var model: SettingsViewModel

	@Before
	fun setUp() {
		settings = Settings(RuntimeEnvironment.getApplication())
		settings.remove("top_actions")
		settings.remove("selection_actions")
		model = SettingsViewModel(settings)
	}

	@After
	fun tearDown() {
		settings.remove("top_actions")
		settings.remove("selection_actions")
	}

	private fun iconCenter(tag: String): Offset {
		val node = rule.onNodeWithTag("reorder_icon_action_$tag", useUnmergedTree = true)
			.fetchSemanticsNode()
		return Offset(
			node.positionInRoot.x + node.size.width / 2f,
			node.positionInRoot.y + node.size.height / 2f,
		)
	}

	private fun rowCenter(tag: String): Offset {
		val node = rule.onNodeWithTag(tag).fetchSemanticsNode()
		return Offset(node.positionInRoot.x + node.size.width / 2f,
			node.positionInRoot.y + node.size.height / 2f)
	}

	private fun settle() {
		rule.mainClock.advanceTimeBy(1000)
		Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1000))
		rule.waitForIdle()
	}

	private fun dragIcon(from: String, to: String) {
		rule.onNodeWithTag("reorder_icon_action_$from", useUnmergedTree = true).performScrollTo()
		rule.waitForIdle()
		val start = iconCenter(from)
		val target = iconCenter(to)
		val root = rule.onRoot().getBoundsInRoot()
		val viewportTop = with(rule.density) { root.top.toPx() }
		val viewportBottom = with(rule.density) { root.bottom.toPx() }
		val offscreen = target.y < viewportTop || target.y > viewportBottom
		rule.mainClock.autoAdvance = false
		if (offscreen) {
			val edge = if (target.y < start.y) viewportTop + 12f else viewportBottom - 12f
			rule.onRoot().performTouchInput {
				down(start)
				moveTo(Offset(start.x, edge))
			}
			settle()
			val landed = iconCenter(to)
			val end = Offset(landed.x, landed.y + if (landed.y < start.y) 0f else 12f)
			rule.onRoot().performTouchInput { moveTo(end) }
			rule.waitForIdle()
			rule.onRoot().performTouchInput { up() }
		} else {
			val step = if (target.y < start.y) -100f else 100f
			val end = Offset(target.x, target.y + if (target.y < start.y) 0f else 12f)
			rule.onRoot().performTouchInput {
				down(start)
				moveTo(Offset(start.x, start.y + step))
				moveTo(end)
			}
			rule.waitForIdle()
			rule.onRoot().performTouchInput { up() }
		}
		rule.waitForIdle()
		rule.mainClock.autoAdvance = true
	}

	@Test
	fun `a scroll that reaches its edge never arms an action drag`() {
		val haptics = RecordingHaptics()
		lateinit var scroll: ScrollState
		rule.setContent {
			CompositionLocalProvider(LocalHapticFeedback provides haptics) {
				scroll = rememberScrollState()
				Column(Modifier.height(250.dp).verticalScroll(scroll)) {
					SelectionBarEditor(model.state, scroll)
				}
			}
		}
		runBlocking { scroll.scrollTo(150) }
		val before = model.state.selectionOrder
		val start = rowCenter("action_EDIT")
		rule.mainClock.autoAdvance = false
		rule.onRoot().performTouchInput {
			down(start)
			moveTo(Offset(start.x, start.y + 600f))
			advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
			moveTo(Offset(start.x, start.y + 620f))
			up()
		}
		rule.mainClock.advanceTimeBy(1000)
		rule.waitForIdle()
		rule.mainClock.autoAdvance = true

		assertEquals(before, model.state.selectionOrder)
		assertTrue("no drag feedback fires for a scroll", haptics.calls.isEmpty())
		rule.onNodeWithTag("insertion_separator").assertDoesNotExist()
	}

	@Test
	fun `a held row signals drag entry without moving`() {
		val haptics = RecordingHaptics()
		rule.setContent {
			CompositionLocalProvider(LocalHapticFeedback provides haptics) {
				TopBarEditor(model.state)
			}
		}
		val start = rowCenter("action_SORT")
		rule.mainClock.autoAdvance = false
		rule.onRoot().performTouchInput {
			down(start)
			advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
		}
		settle()

		assertEquals(listOf(HapticFeedbackType.LongPress), haptics.calls)
		rule.onNodeWithTag("insertion_separator").assertExists()
		val target = rowCenter("action_FILTER")
		rule.onRoot().performTouchInput { moveTo(Offset(target.x, target.y + 200f)) }
		settle()
		rule.onRoot().performTouchInput { up() }
		settle()
		assertEquals(listOf(ExplorerAction.SELECT_ALL, ExplorerAction.FILTER, ExplorerAction.SORT),
			model.state.topOrder)
		assertEquals(listOf(HapticFeedbackType.LongPress), haptics.calls)
		rule.onNodeWithTag("insertion_separator").assertDoesNotExist()
	}

	@Test
	fun `semantic actions reorder without a pointer`() {
		rule.setContent { TopBarEditor(model.state) }
		val row = rule.onNodeWithTag("action_SORT")
		val actions = row.fetchSemanticsNode().config[SemanticsActions.CustomActions]

		rule.runOnIdle { actions.single { it.label == "Move earlier" }.action() }

		assertEquals(listOf(ExplorerAction.SORT, ExplorerAction.SELECT_ALL, ExplorerAction.FILTER),
			model.state.topOrder)
	}

	@Test
	fun `icon drags move top actions to every exact slot`() {
		rule.setContent {
			val scroll = rememberScrollState()
			Column(Modifier.verticalScroll(scroll)) {
				TopBarEditor(model.state, scroll)
			}
		}
		rule.waitForIdle()
		val selectAll = ExplorerAction.SELECT_ALL
		val sort = ExplorerAction.SORT
		val filter = ExplorerAction.FILTER

		dragIcon("SORT", "SELECT_ALL")
		assertEquals(listOf(sort, selectAll, filter), model.state.topOrder)

		dragIcon("FILTER", "SORT")
		assertEquals(listOf(filter, sort, selectAll), model.state.topOrder)

		dragIcon("SELECT_ALL", "SORT")
		assertEquals(listOf(filter, selectAll, sort), model.state.topOrder)

		dragIcon("SORT", "FILTER")
		assertEquals(listOf(sort, filter, selectAll), model.state.topOrder)
		assertEquals(model.state.topOrder, TopActionConfig.load(settings).order)
	}

	@Test
	fun `icon drags move selection actions without confusing later row identities`() {
		rule.setContent {
			val scroll = rememberScrollState()
			Column(Modifier.verticalScroll(scroll)) {
				SelectionBarEditor(model.state, scroll)
			}
		}
		rule.waitForIdle()
		val test = SelectionAction.TEST
		val cut = SelectionAction.CUT
		val add = SelectionAction.ADD_TO_TEST
		val goto = SelectionAction.GOTO
		val edit = SelectionAction.EDIT
		val delete = SelectionAction.DELETE
		val reference = SelectionAction.REFERENCE
		val flip = SelectionAction.FLIP
		val export = SelectionAction.EXPORT

		dragIcon("ADD_TO_TEST", "TEST")
		assertEquals(listOf(add, test, cut, goto, edit, delete, reference, flip, export), model.state.selectionOrder)

		dragIcon("EXPORT", "ADD_TO_TEST")
		assertEquals(listOf(export, add, test, cut, goto, edit, delete, reference, flip), model.state.selectionOrder)

		dragIcon("FLIP", "ADD_TO_TEST")
		assertEquals(listOf(export, flip, add, test, cut, goto, edit, delete, reference), model.state.selectionOrder)

		dragIcon("REFERENCE", "ADD_TO_TEST")
		assertEquals(listOf(export, flip, reference, add, test, cut, goto, edit, delete), model.state.selectionOrder)

		dragIcon("EXPORT", "DELETE")
		assertEquals(listOf(flip, reference, add, test, cut, goto, edit, delete, export), model.state.selectionOrder)
		assertEquals(model.state.selectionOrder, ActionConfig.load(settings).order)
	}
}
