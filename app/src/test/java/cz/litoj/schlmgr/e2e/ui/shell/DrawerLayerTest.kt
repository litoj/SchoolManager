package cz.litoj.schlmgr.e2e.ui.shell

import androidx.compose.material.Button
import androidx.compose.material.Text
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import cz.litoj.schlmgr.R
import cz.litoj.schlmgr.ui.shell.DrawerLayer
import cz.litoj.schlmgr.ui.shell.rememberDrawerLayerState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DrawerLayerTest {

	@get:Rule
	val rule = createComposeRule()

	private fun openDrawer() {
		val state = rememberState()
		rule.runOnIdle { state.open() }
		rule.mainClock.advanceTimeBy(2_000)
		rule.waitForIdle()
	}

	private fun rememberState(): cz.litoj.schlmgr.ui.shell.DrawerLayerState {
		lateinit var state: cz.litoj.schlmgr.ui.shell.DrawerLayerState
		rule.setContent {
			state = rememberDrawerLayerState()
			DrawerLayer(
				state = state,
				drawerContent = { Text("Settings") },
				content = { Button(onClick = {}) { Text("Background action") } },
			)
		}
		rule.waitForIdle()
		return state
	}

	@Test
	fun `an open drawer hides the background semantics`() {
		openDrawer()

		rule.onNodeWithText("Background action").assertDoesNotExist()
		rule.onNodeWithText("Settings").assertExists()
	}

	@Test
	fun `an open drawer focuses its semantic panel`() {
		openDrawer()
		val title = RuntimeEnvironment.getApplication().getString(R.string.menu_label)
		val panel = SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, title) and
			SemanticsMatcher.expectValue(SemanticsProperties.Focused, true)

		rule.onNode(panel).assertExists()
	}
}
