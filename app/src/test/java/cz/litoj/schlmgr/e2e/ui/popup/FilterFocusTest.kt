package cz.litoj.schlmgr.e2e.ui.popup

import android.view.View
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.room.Room
import cz.litoj.schlmgr.app.AppDependencies
import cz.litoj.schlmgr.app.GlobalDependencies
import cz.litoj.schlmgr.data.ItemRepository
import cz.litoj.schlmgr.data.db.ItemDatabase
import cz.litoj.schlmgr.ui.popup.DialogHost
import cz.litoj.schlmgr.ui.popup.Dialogs
import cz.litoj.schlmgr.ui.screen.subjects.MainExplorerViewModel
import cz.litoj.schlmgr.ui.screen.subjects.SubjectsScreen
import cz.litoj.schlmgr.ui.viewmodel.NavigationHistory
import kotlinx.coroutines.Dispatchers
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Apply returns focus to the field that supplied the filter door. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp")
class FilterFocusTest {

	@get:Rule
	val rule = createComposeRule()

	private lateinit var db: ItemDatabase
	private lateinit var dependencies: AppDependencies
	private lateinit var view: View

	@Before
	fun setUp() {
		GlobalDependencies.appContext = RuntimeEnvironment.getApplication()
		db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), ItemDatabase::class.java)
			.allowMainThreadQueries()
			.setQueryExecutor(Runnable::run)
			.setTransactionExecutor(Runnable::run)
			.build()
		dependencies = AppDependencies(RuntimeEnvironment.getApplication(), db)
		ItemRepository.initForTest(db)
		ItemRepository.ensureRoot()
		val subject = ItemRepository.createSubject("A", null)
		ItemRepository.createChapter(subject.id, "c1", null)
	}

	@After
	fun tearDown() {
		Dialogs.clear()
		db.close()
		ItemRepository.resetForTest()
	}

	private fun show() {
		val model = MainExplorerViewModel(
			NavigationHistory(), Dispatchers.Unconfined,
			graphs = dependencies.graphQueries,
			editor = dependencies.itemEditor,
			itemTransferService = dependencies.itemTransfer,
			flipper = dependencies.flipper,
			settings = dependencies.settings,
			userMessages = dependencies.userMessages,
		)
		rule.setContent {
			view = LocalView.current
			SubjectsScreen(model, dependencies.settings, dependencies.userMessages, {}, {}, {})
			DialogHost()
		}
		rule.waitForIdle()
		rule.onNodeWithText("A").performClick()
		rule.waitForIdle()
	}

	private fun openFilter() {
		rule.onNodeWithContentDescription("Filter by").performClick()
		rule.onNodeWithText("Search filter").assertExists()
	}

	private fun keyboard(visible: Boolean) {
		rule.runOnIdle {
			val ime = WindowInsetsCompat.Type.ime()
			ViewCompat.dispatchApplyWindowInsets(view, WindowInsetsCompat.Builder()
				.setInsets(ime, Insets.of(0, 0, 0, if (visible) 300 else 0))
				.setVisible(ime, visible)
				.build())
		}
		rule.waitForIdle()
	}

	@Test
	fun `apply from the closed list opens no search field`() {
		show()

		openFilter()
		rule.onNodeWithText("Apply").performClick()

		rule.onAllNodes(hasSetTextAction()).assertCountEquals(0)
		rule.onNodeWithContentDescription("Search").assertExists()
	}

	@Test
	fun `apply from the open field restores its focus`() {
		show()
		rule.onNodeWithContentDescription("Search").performClick()
		rule.onNode(hasSetTextAction()).assertIsFocused()
		keyboard(visible = true)

		openFilter()
		keyboard(visible = false)
		rule.onNodeWithText("Apply").performClick()

		rule.onNode(hasSetTextAction()).assertIsFocused()
	}

	@Test
	@Config(qualifiers = "w320dp-h700dp")
	fun `the filter entry in more opens the editor directly`() {
		show()
		rule.onNodeWithContentDescription("More").performClick()
		rule.onNodeWithText("Filter by").performClick()

		rule.onNodeWithText("Search filter").assertExists()
	}
}
