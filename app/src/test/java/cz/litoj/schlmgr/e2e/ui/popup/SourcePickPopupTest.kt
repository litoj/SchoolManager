package cz.litoj.schlmgr.e2e.ui.popup

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import cz.litoj.schlmgr.data.db.DbItem
import cz.litoj.schlmgr.data.db.ItemKind
import cz.litoj.schlmgr.ui.popup.Dialogs
import cz.litoj.schlmgr.ui.popup.SourcePickPopup
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SourcePickPopupTest {

	@get:Rule
	val rule = createComposeRule()

	@After
	fun tearDown() {
		Dialogs.clear()
	}

	@Test
	fun `a long source chain scrolls to its last folder`() {
		val path = List(20) { index ->
			DbItem(id = index + 1, name = "folder $index with a long name", description = "", type = ItemKind.CHAPTER)
		}
		val popup = SourcePickPopup(listOf(path), emptyList()) {}
		rule.setContent { popup.Content() }
		val scrollable = SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange)
		assertTrue("the chain has a horizontal scroll range",
			rule.onAllNodes(scrollable).fetchSemanticsNodes().isNotEmpty())

		rule.onNodeWithText("folder 19 with a long name").performScrollTo().assertIsDisplayed()
	}
}
