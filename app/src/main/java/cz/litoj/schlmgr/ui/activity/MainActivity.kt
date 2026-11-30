package cz.litoj.schlmgr.ui.activity

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.content.edit
import androidx.compose.runtime.mutableStateOf
import cz.litoj.schlmgr.app.AppDependencies
import cz.litoj.schlmgr.app.UserMessages.UiMessage
import cz.litoj.schlmgr.ui.shell.MainLaunchTarget
import cz.litoj.schlmgr.ui.shell.PendingLaunchTargets
import cz.litoj.schlmgr.ui.shell.NotificationPermissionPrompt
import cz.litoj.schlmgr.ui.shell.SchlMgrApp

/**
 * The only shell activity of the app.
 * - starts the program state before the first composition reads the database.
 * - hands the window to [SchlMgrApp].
 */
class MainActivity : ComponentActivity() {

	private val launchTargets = mutableStateOf(PendingLaunchTargets())
	private lateinit var dependencies: AppDependencies

	override fun onCreate(savedInstanceState: Bundle?) {
		super.onCreate(savedInstanceState)
		dependencies = startAppShell()
		launchTargets.value = savedInstanceState?.let(::restoreLaunchTargets)
			?: consumeLaunchTarget(applicationContext, intent)
				?.let { PendingLaunchTargets().add(it) }
			?: PendingLaunchTargets()
		setContent {
			SchlMgrApp(dependencies, launchTargets.value) { target ->
				launchTargets.value = launchTargets.value.consume(target)
			}
			NotificationPermissionPrompt(dependencies.settings)
		}
	}

	override fun onNewIntent(intent: Intent) {
		super.onNewIntent(intent)
		setIntent(intent)
		consumeLaunchTarget(applicationContext, intent)?.let { launchTargets.value = launchTargets.value.add(it) }
	}

	override fun onSaveInstanceState(outState: Bundle) {
		super.onSaveInstanceState(outState)
		val targets = launchTargets.value.asList()
		outState.putInt("pending_target_count", targets.size)
		targets.forEachIndexed { index, target ->
			outState.putIntegerArrayList("pending_$index.path", ArrayList(target.path))
			outState.putBoolean("pending_$index.scroll", target.scrollToBottom)
			outState.putInt("pending_$index.report", target.reportId)
		}
	}

	private fun restoreLaunchTargets(saved: Bundle): PendingLaunchTargets {
		var targets = PendingLaunchTargets()
		for (index in 0 until saved.getInt("pending_target_count")) {
			val id = saved.getInt("pending_$index.report", -1)
			val path = saved.getIntegerArrayList("pending_$index.path") ?: continue
			targets = targets.add(MainLaunchTarget(
				path.toList(), saved.getBoolean("pending_$index.scroll"), reportFor(applicationContext, id), id,
			))
		}
		return targets
	}

	companion object {
		const val EXTRA_PATH = "main_path"
		const val EXTRA_SCROLL = "main_scroll"
		const val EXTRA_REPORT_ID = "main_import_report_id"

		private const val STORE = "import_delivery"
		private const val NEXT_ID = "next_import_report_id"

		private fun reports(context: Context) = context.getSharedPreferences(STORE, Context.MODE_PRIVATE)

		@Synchronized
		internal fun registerImportReport(context: Context, report: UiMessage.Text): Int {
			val prefs = reports(context)
			val id = prefs.getInt(NEXT_ID, 0) + 1
			prefs.edit {
				putInt(NEXT_ID, id)
				.putString("report_$id.text", report.text)
				.putString("report_$id.full", report.fullText)
				.putString("report_$id.action", report.actionLabel)
			}
			return id
		}

		@Synchronized
		private fun reportFor(context: Context, id: Int): UiMessage.Text? {
			if (id < 0) return null
			val prefs = reports(context)
			val text = prefs.getString("report_$id.text", null) ?: return null
			val fullText = prefs.getString("report_$id.full", null) ?: return null
			return UiMessage.Text(text, fullText, prefs.getString("report_$id.action", null))
		}

		@Synchronized
		internal fun completeImportReport(context: Context, id: Int) {
			if (id < 0) return
			reports(context).edit {
				remove("report_$id.text")
				remove("report_$id.full")
				remove("report_$id.action")
			}
		}

		/**
		 * Reads the import destination and clears its extras.
		 * - a rotation recreates the activity on the same intent, so the target
		 *   must not fire twice.
		 */
		internal fun consumeLaunchTarget(context: Context, intent: Intent): MainLaunchTarget? {
			val path = intent.getIntegerArrayListExtra(EXTRA_PATH)
			val scroll = intent.getBooleanExtra(EXTRA_SCROLL, false)
			intent.removeExtra(EXTRA_PATH)
			intent.removeExtra(EXTRA_SCROLL)
			if (path == null) return null
			val id = intent.getIntExtra(EXTRA_REPORT_ID, -1)
			return MainLaunchTarget(path.toList(), scroll, reportFor(context, id), id)
		}
	}
}
