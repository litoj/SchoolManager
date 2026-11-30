package cz.litoj.schlmgr.unit.ui.activity

import android.content.Intent
import org.junit.Before
import cz.litoj.schlmgr.app.UserMessages.UiMessage
import cz.litoj.schlmgr.ui.activity.MainActivity
import cz.litoj.schlmgr.ui.shell.MainLaunchTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.Assert.assertNotEquals
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * - the import destination clears with its read, so a rotation fires it once.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MainActivityTest {

	private val context get() = RuntimeEnvironment.getApplication()

	@Before
	fun clearPendingReports() {
		context.getSharedPreferences("import_delivery", 0).edit().clear().commit()
	}

	@Test
	fun `a launch target reads once and clears its extras`() {
		val intent = Intent()
		intent.putIntegerArrayListExtra(MainActivity.EXTRA_PATH, arrayListOf(3, 7))
		intent.putExtra(MainActivity.EXTRA_SCROLL, true)

		val target = MainActivity.consumeLaunchTarget(context, intent)

		assertEquals(listOf(3, 7), target?.path)
		assertTrue(target?.scrollToBottom == true)
		// the recreation hands the same intent over again, the extras are gone
		assertNull(MainActivity.consumeLaunchTarget(context, intent))
	}

	@Test
	fun `a launch carries its import report once`() {
		val intent = Intent()
		intent.putIntegerArrayListExtra(MainActivity.EXTRA_PATH, arrayListOf(2))
		val report = UiMessage.Text("Imported", "x".repeat(2_000_000))
		intent.putExtra(MainActivity.EXTRA_REPORT_ID, MainActivity.registerImportReport(context, report))

		val target = MainActivity.consumeLaunchTarget(context, intent)

		assertEquals(report, target?.report)
		assertNull(MainActivity.consumeLaunchTarget(context, intent))
	}

	@Test
	fun `overlapping reports keep their owners and clear when displayed`() {
		val first = targetWithReport("first")
		val second = targetWithReport("second")
		assertNotEquals(first.second.reportId, second.second.reportId)

		assertEquals("second", checkNotNull(second.second.report).text)
		MainActivity.completeImportReport(context, second.second.reportId)

		val reentry = Intent(first.first).putIntegerArrayListExtra(MainActivity.EXTRA_PATH, arrayListOf(3))
		val revived = checkNotNull(MainActivity.consumeLaunchTarget(context, reentry))
		assertEquals("first", checkNotNull(revived.report).text)
		MainActivity.completeImportReport(context, revived.reportId)
	}

	private fun targetWithReport(text: String): Pair<Intent, MainLaunchTarget> {
		val id = MainActivity.registerImportReport(context, UiMessage.Text(text, text))
		val intent = Intent()
			.putIntegerArrayListExtra(MainActivity.EXTRA_PATH, arrayListOf(3))
			.putExtra(MainActivity.EXTRA_REPORT_ID, id)
		return intent to checkNotNull(MainActivity.consumeLaunchTarget(context, intent))
	}

	@Test
	fun `an intent without the path extra holds no target`() {
		assertNull(MainActivity.consumeLaunchTarget(context, Intent()))
	}
}
