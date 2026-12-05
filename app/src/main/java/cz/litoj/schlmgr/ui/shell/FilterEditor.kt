package cz.litoj.schlmgr.ui.shell

import cz.litoj.schlmgr.ui.popup.CriterionPopup
import cz.litoj.schlmgr.ui.search.Criterion
import cz.litoj.schlmgr.ui.viewmodel.ExplorerViewModel
import cz.litoj.schlmgr.ui.viewmodel.MenuId

/**
 * The editor of one filter of [host], shared by the filter chips and the header menu.
 * - the header offers all tags, while a chip opens its own criterion.
 */
fun editFilter(host: ExplorerViewModel<*>, criterion: Criterion?) {
	CriterionPopup(host.searchQuery(), criterion, host::applyFilter, host::dropFilter)
}

/** The header's Filter action opens the editor before a tag is chosen. */
fun pickExplorerMenu(host: ExplorerViewModel<*>, id: Int) {
	if (id == MenuId.FILTER) editFilter(host, null)
	else host.onMenuItemClick(id)
}
