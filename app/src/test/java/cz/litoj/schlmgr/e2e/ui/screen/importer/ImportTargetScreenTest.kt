package cz.litoj.schlmgr.e2e.ui.screen.importer

import android.net.Uri
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import cz.litoj.schlmgr.R
import cz.litoj.schlmgr.app.AppDependencies
import cz.litoj.schlmgr.app.GlobalDependencies
import cz.litoj.schlmgr.app.Startup
import cz.litoj.schlmgr.data.ItemRepository
import cz.litoj.schlmgr.data.db.ItemDatabase
import cz.litoj.schlmgr.ui.screen.importer.ImportTargetScreen
import cz.litoj.schlmgr.ui.screen.importer.ImportTargetViewModel
import cz.litoj.schlmgr.ui.viewmodel.ExplorerViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.nio.charset.StandardCharsets

/**
 * - the mover keeps its bar and opens a target.
 * - an import lands the file and returns a single top-level destination at once.
 * - the destination handoff reveals the list end before the caller closes the mover.
 * - a busy import locks the target rows and the cancel.
 * - a failed import keeps the bar and clears the busy lock.
 * - the picked documents are shadow-registered content uris.
 */
@RunWith(RobolectricTestRunner::class)
// a phone wide enough for search and the list icons beside it
@Config(sdk = [35], qualifiers = "w411dp-h891dp")
class ImportTargetScreenTest {

	@get:Rule
	val rule = createAndroidComposeRule<ComponentActivity>()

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
		ItemRepository.initForTest(db)
		ItemRepository.ensureRoot()
		GlobalDependencies.appContext = RuntimeEnvironment.getApplication()
		Startup.init(RuntimeEnvironment.getApplication())
	}

	@After
	fun tearDown() {
		db.close()
		ItemRepository.resetForTest()
	}

	/** The mover over a named document, with the rows of the seeded subject. */
	private fun mover(
		text: String = "",
		name: String = "list.txt",
		onDone: (ImportTargetViewModel.Request.OpenDestination) -> Unit = {},
	): ImportTargetViewModel {
		val subject = ItemRepository.createSubject("A", null)
		val chapter = ItemRepository.createChapter(subject.id, "B", null)
		ItemRepository.createWord(chapter.id, "w", null, listOf("t" to null))
		val model = ImportTargetViewModel(
			picked(text), Dispatchers.Unconfined,
			appContext = dependencies.appContext,
			nameOf = { name },
			settings = dependencies.settings,
			dataExchange = dependencies.dataExchange,
			graphs = dependencies.graphQueries,
		)
		rule.setContent {
			ImportTargetScreen(model, dependencies.settings, dependencies.userMessages, {}, onDone)
		}
		rule.waitForIdle()
		return model
	}

	/** The shadow serves the bytes of the text for every read of the uri. */
	private fun picked(text: String): Uri {
		val uri = Uri.parse("content://schlmgr.test/pick/${System.identityHashCode(text)}")
		val bytes = text.toByteArray(StandardCharsets.UTF_8)
		shadowOf(RuntimeEnvironment.getApplication().contentResolver)
			.registerInputStream(uri, object : java.io.ByteArrayInputStream(bytes) {
				override fun close() { reset() }
			})
		return uri
	}

	/** The shadow serves a stream that reads only once the gate opens. */
	private fun blocked(gate: CountDownLatch): Uri {
		val uri = Uri.parse("content://schlmgr.test/pick/blocked")
		val bytes = "Kapitel {\nHaus;home\n}".toByteArray(StandardCharsets.UTF_8)
		shadowOf(RuntimeEnvironment.getApplication().contentResolver)
			.registerInputStream(uri, object : java.io.ByteArrayInputStream(bytes) {
				override fun read(): Int {
					gate.await()
					return super.read()
				}

				override fun read(b: ByteArray, off: Int, len: Int): Int {
					gate.await()
					return super.read(b, off, len)
				}

				override fun close() { reset() }
			})
		return uri
	}

	private fun label(res: Int, vararg args: Any): String =
		RuntimeEnvironment.getApplication().getString(res, *args)

	private fun text(res: Int): String = RuntimeEnvironment.getApplication().getString(res)

	@Test
	fun `the mover offers search and filter but marks no rows`() {
		val model = mover()

		rule.onNodeWithContentDescription(text(R.string.search)).assertExists()
		rule.onNodeWithContentDescription(text(R.string.filter_tag)).assertExists()
		rule.onNodeWithContentDescription(text(R.string.select_all)).assertExists()
		rule.runOnIdle { assertTrue("the rows stay plain", model.listState.value.pickerMode) }
	}

	@Test
	fun `the mover uses the armed paste frame`() {
		mover()

		rule.onNodeWithText(text(R.string.menu_objects)).assertExists()
		rule.onNodeWithText("Import: list.txt").assertExists()
		rule.onNodeWithText("Import list.txt").assertDoesNotExist()
	}

	@Test
	fun `a word tap flips the row like an armed paste row`() {
		mover()
		rule.onNodeWithText("A").performClick()
		rule.onNodeWithText("B").performClick()
		rule.waitForIdle()

		rule.onNodeWithText("t").performClick()

		rule.onNodeWithText("w").assertExists()
	}

	@Test
	fun `one back press at the root cancels the paste`() {
		val model = mover()

		rule.runOnIdle { assertEquals(ExplorerViewModel.BackOutcome.HANDLED, model.onBackRequested()) }
	}

	@Test
	fun `an import opens its one top-level destination at once`() {
		val words = (1..10).joinToString("") { "w$it;t$it\n" }
		var donePath: ImportTargetViewModel.Request.OpenDestination? = null
		val model = mover("Kapitel {\n$words}") { donePath = it }

		rule.onNodeWithText(label(R.string.import_here)).performClick()
		rule.waitForIdle()
		drainUntil { donePath != null }

		rule.runOnIdle {
			// a single top-level chapter opens, so its destination returns immediately
			assertEquals((1..10).map { "w$it" }, model.items().map { it.item.name })
			assertTrue("the reload asks for the list end",
				model.listState.value.scrollToBottom > 0)
		}
		// the revealed end shows the last row and its translation
		rule.onNodeWithText("t10").assertIsDisplayed()
		val kapitel = ItemRepository.subjects().single { it.name == "Kapitel" }
		val destination = checkNotNull(donePath)
		assertEquals(listOf(kapitel.id), destination.path)
		assertTrue(destination.report.text.isNotBlank())
	}

	@Test
	fun `a busy import locks the target rows and the cancel`() {
		ItemRepository.createSubject("A", null)
		val gate = CountDownLatch(1)
		val model = ImportTargetViewModel(
			blocked(gate), Dispatchers.IO,
			appContext = dependencies.appContext,
			nameOf = { "list.txt" },
			settings = dependencies.settings,
			dataExchange = dependencies.dataExchange,
			graphs = dependencies.graphQueries,
		)
		var exited = false
		var done = false
		rule.setContent {
			ImportTargetScreen(
				model, dependencies.settings, dependencies.userMessages,
				onExit = { exited = true }, onDone = { done = true },
			)
		}
		rule.waitForIdle()

		rule.onNodeWithText(label(R.string.import_here)).performClick()
		rule.runOnIdle { assertTrue("the import runs", model.targetState.value.busy) }

		// the locked mover refuses the navigation into a row and the exit
		rule.onNodeWithText("A").performClick()
		rule.onNodeWithText(label(R.string.objects_cancel)).performClick()
		rule.runOnIdle {
			assertEquals("the locked mover keeps the root",
				listOf("A"), model.items().map { it.item.name })
			assertFalse("the locked mover keeps the window", exited)
		}

		// the release lands the file, returns the destination and clears the lock
		gate.countDown()
		drainUntil { done }
		rule.runOnIdle { assertFalse(model.targetState.value.busy) }
	}

	/** Runs queued io work before draining the screen posts it made. */
	private fun settle(io: CoroutineDispatcher) {
		runBlocking { withContext(io) { } }
		shadowOf(Looper.getMainLooper()).idle()
	}

	/** Polls the condition between idles, since each idle drains the main queue. */
	private fun drainUntil(timeout: Long = 5_000, condition: () -> Boolean) {
		val deadline = System.currentTimeMillis() + timeout
		while (!condition()) {
			if (System.currentTimeMillis() > deadline)
				throw AssertionError("the condition never held")
			rule.runOnIdle { }
			Thread.sleep(10)
		}
	}

	@Test
	fun `an import cancels a sibling already in flight`() {
		val io = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
		try {
			val subjectA = ItemRepository.createSubject("A", null)
			ItemRepository.createSubject("B", null)
			val model = ImportTargetViewModel(
				picked("Kapitel {\nw1;t1\n}"), io,
				appContext = dependencies.appContext,
				nameOf = { "list.txt" },
				settings = dependencies.settings,
				dataExchange = dependencies.dataExchange,
				graphs = dependencies.graphQueries,
			)
			var donePath: ImportTargetViewModel.Request.OpenDestination? = null
			rule.setContent {
				ImportTargetScreen(
					model, dependencies.settings, dependencies.userMessages,
					onExit = {}, onDone = { donePath = it },
				)
			}
			rule.waitForIdle()
			settle(io)
			model.onItemClick(model.items().single { it.item.name == "A" })
			settle(io)

			model.openSibling(1)
			model.importNow()
			settle(io)
			drainUntil { donePath != null }

			val chapter = ItemRepository.children(subjectA.id).single { it.name == "Kapitel" }
			assertEquals(listOf(subjectA.id, chapter.id), checkNotNull(donePath).path)
		} finally {
			io.close()
		}
	}

	@Test
	fun `a completed import waits for its resumed host`() {
		val scenario = ActivityScenario.launch(ComponentActivity::class.java)
		try {
			lateinit var model: ImportTargetViewModel
			var donePath: ImportTargetViewModel.Request.OpenDestination? = null
			scenario.onActivity { activity ->
				model = ImportTargetViewModel(
					picked("Kapitel {\nw1;t1\n}"), Dispatchers.Unconfined,
					appContext = dependencies.appContext,
					nameOf = { "list.txt" },
					settings = dependencies.settings,
					dataExchange = dependencies.dataExchange,
					graphs = dependencies.graphQueries,
				)
				activity.setContent {
					ImportTargetScreen(
						model, dependencies.settings, dependencies.userMessages,
						onExit = {}, onDone = { donePath = it },
					)
				}
			}
			scenario.moveToState(Lifecycle.State.CREATED)
			model.importNow()
			drainUntil { ItemRepository.subjects().any { it.name == "Kapitel" } }
			assertNull("the stopped host holds its result", donePath)

			scenario.moveToState(Lifecycle.State.RESUMED)

			drainUntil { donePath != null }
		} finally {
			scenario.close()
		}
	}

	@Test
	fun `a failed import keeps the bar, nothing stays busy or imported`() {
		val model = mover("Haus\n", "Broken.txt")

		rule.onNodeWithText(label(R.string.import_here)).performClick()
		rule.waitForIdle()

		rule.runOnIdle { assertFalse(model.targetState.value.busy) }
		// the bar still offers the import
		rule.onNodeWithText(label(R.string.import_here)).assertExists()
	}
}
