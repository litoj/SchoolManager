package cz.litoj.schlmgr.e2e.ui.activity

import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.test.core.app.ActivityScenario
import cz.litoj.schlmgr.app.Startup
import cz.litoj.schlmgr.data.ItemRepository
import cz.litoj.schlmgr.ui.activity.MainActivity
import cz.litoj.schlmgr.ui.activity.SettingsActivity
import cz.litoj.schlmgr.ui.popup.Dialogs
import cz.litoj.schlmgr.ui.viewmodel.ExplorerAction
import cz.litoj.schlmgr.ui.viewmodel.SettingsViewModel
import cz.litoj.schlmgr.ui.viewmodel.TopActionConfig
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp")
class SettingsRoundTripTest {

	@get:Rule
	val rule = createComposeRule()

	@After
	fun tearDown() {
		Startup.dependencies.settings.remove("top_actions")
		ItemRepository.resetForTest()
		Dialogs.clear()
	}

	@Test
	fun `a top order changed in Settings lands in the retained main composition`() {
		val main = ActivityScenario.launch(MainActivity::class.java)
		val settings = ActivityScenario.launch(SettingsActivity::class.java)
		rule.waitForIdle()

		rule.runOnIdle { SettingsViewModel(Startup.dependencies.settings).state.moveTopAction(1, 0) }
		assertEquals(listOf(ExplorerAction.SORT, ExplorerAction.SELECT_ALL, ExplorerAction.FILTER),
			TopActionConfig.load(Startup.dependencies.settings).order)
		settings.close()
		main.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
		rule.waitForIdle()

		val sortLeft = rule.onNodeWithContentDescription("Sort by").getBoundsInRoot().left
		val selectAllLeft = rule.onNodeWithContentDescription("Select all").getBoundsInRoot().left
		val filterLeft = rule.onNodeWithContentDescription("Filter by").getBoundsInRoot().left
		assertTrue("the saved order renders after the activity round trip",
			sortLeft < selectAllLeft && selectAllLeft < filterLeft)
		main.close()
	}
}
