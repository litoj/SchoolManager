package cz.litoj.schlmgr.ui.component

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import cz.litoj.schlmgr.app.Settings

/**
 * The extra tap width of the row number, spread over the type icon.
 * - the settings slider sets it in percent, a live list re-renders through the Compose state.
 * - zero keeps the number's bounds, a hundred reaches the end of the colored band.
 */
object RowReactMargin {
	var percent by mutableIntStateOf(DEFAULT_PERCENT)
		private set

	/** Reads the stored value, called before the first composition. */
	fun applyStoredOptions(settings: Settings) {
		percent = settings.getInt(KEY, DEFAULT_PERCENT).coerceIn(0, 100)
	}

	/** One mutation door, the settings slider owns it. */
	fun setMargin(settings: Settings, percent: Int) {
		this.percent = percent.coerceIn(0, 100)
		settings.set(KEY, this.percent)
	}

	const val DEFAULT_PERCENT = 0
	private const val KEY = "rowReactMargin"
}
