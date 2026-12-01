package cz.litoj.schlmgr.e2e.ui.component

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import cz.litoj.schlmgr.R
import cz.litoj.schlmgr.ui.component.InfoActionIcon
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class InfoActionIconTest {

	@get:Rule
	val rule = createComposeRule()

	@Test
	fun `the action names its row and responds through semantics`() {
		var opened = false
		rule.setContent { InfoActionIcon("xyz") { opened = true } }
		val label = RuntimeEnvironment.getApplication().getString(R.string.action_show_description, "xyz")

		rule.onNodeWithContentDescription(label).performClick()

		assertTrue(opened)
	}
}
