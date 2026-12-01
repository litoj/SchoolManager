package cz.litoj.schlmgr.ui.viewmodel

import cz.litoj.schlmgr.R
import cz.litoj.schlmgr.ui.search.SearchTag
import cz.litoj.schlmgr.ui.search.label
import cz.litoj.schlmgr.ui.shell.MenuEntry

/**
 * The menu form of the open list.
 * - both browse kinds share the menu, the New palette tells them apart.
 */
enum class ExplorerMenuKind { ROOT, CONTAINER, SEARCH }

/** Legacy integer widget ids, whose values and metadata live in [ExplorerAction]. */
object MenuId {
	val NEW_SUBJECT = ExplorerAction.NEW_SUBJECT.menuId
	val NEW_CHAPTER = ExplorerAction.NEW_CHAPTER.menuId
	val NEW_WORD = ExplorerAction.NEW_WORD.menuId
	val NEW_NOTE = ExplorerAction.NEW_NOTE.menuId
	val IMPORT_FILE = ExplorerAction.IMPORT_FILE.menuId
	val EXPORT = ExplorerAction.EXPORT.menuId
	val FLIP = ExplorerAction.FLIP.menuId
	val REFERENCE = ExplorerAction.REFERENCE.menuId
	val SORT_ALPHA_AZ = ExplorerAction.SORT_ALPHA_AZ.menuId
	val SORT_ALPHA_ZA = ExplorerAction.SORT_ALPHA_ZA.menuId
	val SORT_SF_01 = ExplorerAction.SORT_SF_01.menuId
	val SORT_SF_10 = ExplorerAction.SORT_SF_10.menuId
	val SORT_LENGTH_01 = ExplorerAction.SORT_LENGTH_01.menuId
	val SORT_LENGTH_10 = ExplorerAction.SORT_LENGTH_10.menuId
	val SORT_DEFAULT = ExplorerAction.SORT_DEFAULT.menuId
	val SORT_PRIORITY = ExplorerAction.SORT_PRIORITY.menuId
	val SORT_RANDOM = ExplorerAction.SORT_RANDOM.menuId
	val TEST = ExplorerAction.TEST.menuId
	val ADD_TO_TEST = ExplorerAction.ADD_TO_TEST.menuId
	val CUT = ExplorerAction.CUT.menuId
	val EDIT = ExplorerAction.EDIT.menuId
	val GOTO = ExplorerAction.GOTO.menuId
	val DELETE = ExplorerAction.DELETE.menuId
	val CLEAR_FILTER = ExplorerAction.CLEAR_FILTER.menuId
	val FILTER_NAME = ExplorerAction.FILTER_NAME.menuId
	val FILTER_TYPE = ExplorerAction.FILTER_TYPE.menuId
	val FILTER_RATE = ExplorerAction.FILTER_RATE.menuId
	val FILTER_TESTED = ExplorerAction.FILTER_TESTED.menuId
	val SELECT_ALL = ExplorerAction.SELECT_ALL.menuId
	val SORT = ExplorerAction.SORT.menuId
	val FILTER = ExplorerAction.FILTER.menuId
}

/**
 * The menu kind of the shown content.
 * - [ExplorerViewModel.menuKind] reads it from the state, so no host picks a kind by hand.
 */
fun menuKindFor(searching: Boolean, pathSize: Int): ExplorerMenuKind = when {
	searching -> ExplorerMenuKind.SEARCH
	pathSize == 0 -> ExplorerMenuKind.ROOT
	else -> ExplorerMenuKind.CONTAINER
}

/**
 * The overflow actions of one list kind as menu rows.
 * - the strip shares this list through its More slot, so both places show one order.
 */
internal fun selectionOverflowMenu(
	config: ActionConfig,
	search: Boolean,
	singleSelected: Boolean,
	exportBlockedReason: Int,
	direct: Int,
): List<MenuEntry> =
	config.overflow(search, direct).map { it.menuEntry(singleSelected, exportBlockedReason) }

/**
 * The more menu of one list kind, the one door every explorer host walks through.
 * - the selection actions come from the config overflow, in the picked order.
 * - the static actions after pinned Search follow [topConfig].
 * - edit and go-to act on one row, so a wider selection mutes them with a reason.
 * - an export of translations only stays in place with its reason.
 *
 * @param exportBlockedReason the reason of an empty writable selection, 0 when it can export
 * @param filterActive whether the search runs a structured filter, which adds its clear row
 * @param searchBlockedReason the reason a search can't run, which mutes the filter too
 * @param selectAllBlockedReason the reason select all can't run, 0 when it can
 */
fun explorerMenu(
	kind: ExplorerMenuKind,
	selecting: Boolean,
	singleSelected: Boolean,
	config: ActionConfig,
	topConfig: TopActionConfig = TopActionConfig(TopActionConfig.DEFAULT_ORDER),
	exportBlockedReason: Int = 0,
	filterActive: Boolean = false,
	direct: Int = 4,
	searchBlockedReason: Int = 0,
	selectAllBlockedReason: Int = 0,
	/** False for a host that marks no rows, so the entry never shows. */
	selectAll: Boolean = true,
): List<MenuEntry> {
	val search = kind == ExplorerMenuKind.SEARCH
	val actions = selectionOverflowMenu(config, search, singleSelected, exportBlockedReason, direct)
	val clear = if (search && filterActive)
		listOf(MenuEntry(MenuId.CLEAR_FILTER, R.string.clear_filter, icon = R.drawable.ic_cancel))
	else emptyList()
	val selectAllEntry = MenuEntry(
		MenuId.SELECT_ALL, R.string.select_all, icon = R.drawable.ic_check_all,
		blockedReason = selectAllBlockedReason,
	)
	val static = mapOf(
		ExplorerAction.SELECT_ALL to if (selectAll) selectAllEntry else null,
		ExplorerAction.SORT to (if (search) searchStatic else browseRows()).single(),
		ExplorerAction.FILTER to filterMenu(searchBlockedReason),
	)
	val lead = topConfig.order.mapNotNull(static::get)
	val menu = if (search) lead + clear + actions else lead + actions
	return menu.filter { it.selectionAction == selecting }
}

private val sortMenu = listOf(
	MenuEntry(MenuId.SORT_DEFAULT, R.string.sort_default),
	MenuEntry(MenuId.SORT_ALPHA_AZ, R.string.sort_alpha_AZ),
	MenuEntry(MenuId.SORT_ALPHA_ZA, R.string.sort_alpha_ZA),
	MenuEntry(MenuId.SORT_SF_01, R.string.sort_sf_01),
	MenuEntry(MenuId.SORT_SF_10, R.string.sort_sf_10),
	MenuEntry(MenuId.SORT_PRIORITY, R.string.sort_priority),
	MenuEntry(MenuId.SORT_LENGTH_01, R.string.sort_length_01),
	MenuEntry(MenuId.SORT_LENGTH_10, R.string.sort_length_10),
	MenuEntry(MenuId.SORT_RANDOM, R.string.sort_random),
)

/** The browse menu rows, where import belongs to the New palette instead. */
private fun browseRows(): List<MenuEntry> = listOf(
	MenuEntry(MenuId.SORT, R.string.sort, icon = R.drawable.ic_sort_black, children = sortMenu),
)

/**
 * The filter tags of the header, the least used one stays in the editor.
 * - a tag pick opens the editor on that tag, so the success rate shows before any search.
 */
private val filterTags = linkedMapOf(
	MenuId.FILTER_NAME to SearchTag.NAME,
	MenuId.FILTER_TYPE to SearchTag.TYPE,
	MenuId.FILTER_RATE to SearchTag.RATE,
	MenuId.FILTER_TESTED to SearchTag.TESTED,
)

/** The tag of one filter leaf id, null for any other id. */
fun filterTagOf(id: Int): SearchTag? = ExplorerAction.of(id)?.filterTag

/** The filter icon of the header, which a blocked search mutes with the same reason. */
private fun filterMenu(searchBlockedReason: Int) = MenuEntry(
	MenuId.FILTER, R.string.filter_tag, icon = R.drawable.ic_filter,
	children = filterTags.map { (id, tag) -> MenuEntry(id, tag.label) },
	blockedReason = searchBlockedReason,
)

private val searchStatic = listOf(
	// no sort-default, since search has no browse order.
	MenuEntry(MenuId.SORT, R.string.sort, icon = R.drawable.ic_sort_black,
		children = sortMenu.filter { it.id != MenuId.SORT_DEFAULT }),
)

/** One overflowed action as a menu row, every action one leaf of its own. */
private fun SelectionAction.menuEntry(
	singleSelected: Boolean,
	exportBlockedReason: Int,
): MenuEntry = MenuEntry(
	menuIdOf(this),
	label,
	icon = icon,
	selectionAction = true,
	blockedReason = when (this) {
		SelectionAction.EDIT, SelectionAction.GOTO ->
			if (singleSelected) 0 else R.string.unavailable_single_row
		// the sheet only fills with a selection that has a line in the format
		SelectionAction.EXPORT -> exportBlockedReason
		else -> 0
	},
)

/** The more-options leaf id of one action. */
fun menuIdOf(action: SelectionAction): Int = action.action.menuId
