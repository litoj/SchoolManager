package cz.litoj.schlmgr.e2e.ui.component

import android.view.View
import android.view.WindowManager.LayoutParams
import android.view.inspector.WindowInspector
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import cz.litoj.schlmgr.R
import cz.litoj.schlmgr.app.UserMessages
import cz.litoj.schlmgr.ui.component.ExplorerSearchControls
import cz.litoj.schlmgr.ui.component.TopBarSearchField
import cz.litoj.schlmgr.ui.shell.MenuEntry
import cz.litoj.schlmgr.ui.shell.TopBarActions
import cz.litoj.schlmgr.ui.viewmodel.MenuId
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TopBarActionsTest {

	@get:Rule
	val rule = createComposeRule()

	private lateinit var view: View

	private val userMessages by lazy(LazyThreadSafetyMode.NONE) {
		UserMessages(RuntimeEnvironment.getApplication())
	}

	private fun show(
		entries: List<MenuEntry>,
		width: androidx.compose.ui.unit.Dp = 320.dp,
		withSearchField: Boolean = false,
	) {
		rule.setContent {
			view = LocalView.current
			Row(Modifier.height(55.dp)) {
				if (withSearchField) TopBarSearchField("", {}, {}, {}, Modifier.weight(1f))
				TopBarActions(entries = entries, width = width, userMessages = userMessages, onPick = {})
			}
		}
	}

	private fun openMore() {
		rule.onNode(hasContentDescription("More") and hasClickAction()).performClick()
	}

	private fun showOpenSearchControls() {
		val filter = MenuEntry(MenuId.FILTER, R.string.filter_tag, icon = R.drawable.ic_filter)
		rule.setContent {
			view = LocalView.current
			Row(Modifier.height(55.dp)) {
				ExplorerSearchControls(
					userMessages = userMessages,
					title = "Items", query = "", fieldOpen = true, searchBlockedReason = 0,
					entries = listOf(
						MenuEntry(2, R.string.sort, icon = R.drawable.ic_sort_black),
						MenuEntry(3, R.string.more_import, icon = R.drawable.ic_download),
						filter,
					),
					width = 150.dp,
					onOpenSearch = {}, onQueryChange = {}, onQuerySubmit = {},
					onDismissSearch = {}, onMenuPick = {},
				)
			}
		}
	}

	private fun assertMoreFocusable(expected: Boolean) {
		val windows = rule.runOnIdle {
			val ime = WindowInsetsCompat.Type.ime()
			ViewCompat.dispatchApplyWindowInsets(view, WindowInsetsCompat.Builder()
				.setInsets(ime, Insets.of(0, 0, 0, 300))
				.setVisible(ime, true)
				.build())
			WindowInspector.getGlobalWindowViews().toSet()
		}

		openMore()
		rule.runOnIdle {
			val popup = WindowInspector.getGlobalWindowViews().single { it !in windows }
			val flags = (popup.layoutParams as LayoutParams).flags
			assertEquals(expected, flags and LayoutParams.FLAG_NOT_FOCUSABLE == 0)
		}
	}

	@Test
	fun `the more dropdown leaves keyboard focus with the empty search field`() {
		showOpenSearchControls()

		assertMoreFocusable(expected = false)
		rule.onNodeWithText("Sort by").assertExists()
		rule.onNode(hasSetTextAction()).assertIsFocused()
	}

	@Test
	fun `a dropdown outside search remains focusable with the IME visible`() {
		show(listOf(MenuEntry(1, R.string.more_import)), withSearchField = true)

		assertMoreFocusable(expected = true)
	}

	@Test
	fun `the open field pins the filter without a second overflow entry`() {
		showOpenSearchControls()

		rule.onAllNodesWithContentDescription("Filter by").assertCountEquals(1)
		rule.onNodeWithContentDescription("Search").assertDoesNotExist()
		openMore()
		rule.onNodeWithText("Filter by").assertDoesNotExist()
	}

	@Test
	fun `an action without an icon opens the more menu even when it fits`() {
		show(
			listOf(
				MenuEntry(1, R.string.search, icon = R.drawable.ic_search),
				MenuEntry(2, R.string.more_import),
			),
		)

		assertEquals(1, rule.onAllNodesWithContentDescription("Search").fetchSemanticsNodes().size)
		rule.onNodeWithContentDescription("More").assertExists()
		openMore()
		rule.onNodeWithText("Import").assertExists()
	}

	@Test
	fun `an action with a glyph fills a bar slot and needs no menu`() {
		show(
			listOf(
				MenuEntry(1, R.string.search, icon = R.drawable.ic_search),
				MenuEntry(2, R.string.more_import, icon = R.drawable.ic_download),
			),
		)

		rule.onNodeWithContentDescription("Import").assertExists()
		rule.onNodeWithContentDescription("More").assertDoesNotExist()
	}

	@Test
	fun `a partial bar keeps the fitting icons and moves the rest into more`() {
		show(
			listOf(
				MenuEntry(1, R.string.search, icon = R.drawable.ic_search),
				MenuEntry(2, R.string.more_import, icon = R.drawable.ic_download),
				MenuEntry(3, R.string.sort, icon = R.drawable.ic_sort_black),
			),
			width = 300.dp,
		)

		// two slots for three icons keep only the first glyph on the bar
		rule.onNodeWithContentDescription("Search").assertExists()
		rule.onNodeWithContentDescription("Import").assertDoesNotExist()
		openMore()
		rule.onNodeWithText("Sort by").assertExists()
	}

	@Test
	fun `a bar too narrow for every icon moves them all into more`() {
		show(
			listOf(
				MenuEntry(1, R.string.search, icon = R.drawable.ic_search),
				MenuEntry(2, R.string.more_import, icon = R.drawable.ic_download),
				MenuEntry(3, R.string.sort, icon = R.drawable.ic_sort_black),
			),
			width = 150.dp,
		)

		rule.onNodeWithContentDescription("Search").assertDoesNotExist()
		openMore()
		rule.onNodeWithText("Search").assertExists()
		rule.onNodeWithText("Import").assertExists()
	}
}
