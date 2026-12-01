package cz.litoj.schlmgr.ui.viewmodel

import cz.litoj.schlmgr.app.Settings

/** The static actions after pinned Search, in their bar and More order. */
class TopActionConfig(val order: List<ExplorerAction>) {

	/** The order with one action moved. */
	fun moved(from: Int, to: Int): TopActionConfig {
		val moved = order.toMutableList()
		moved.add(to, moved.removeAt(from))
		return TopActionConfig(moved)
	}

	companion object {

		val DEFAULT_ORDER = listOf(
			ExplorerAction.SELECT_ALL, ExplorerAction.SORT, ExplorerAction.FILTER,
		)

		/** Reads a complete custom order, with a damaged record falling back to the default. */
		fun load(settings: Settings): TopActionConfig {
			val stored = settings.getString(ORDER_KEY, "").split(',')
				.mapNotNull { id -> ExplorerAction.entries.firstOrNull { it.name == id } }
			val order = if (stored.size == DEFAULT_ORDER.size && stored.toSet() == DEFAULT_ORDER.toSet())
				stored else DEFAULT_ORDER
			return TopActionConfig(order)
		}

		/** Writes the order, which the loader validates anyway. */
		fun save(settings: Settings, order: List<ExplorerAction>) {
			settings.set(ORDER_KEY, order.joinToString(",") { it.name })
		}

		private const val ORDER_KEY = "top_actions"
	}
}
