package cz.litoj.schlmgr.ui.component

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.litoj.schlmgr.R
import cz.litoj.schlmgr.app.Settings
import cz.litoj.schlmgr.app.UserMessages
import cz.litoj.schlmgr.ui.shell.TopBar
import cz.litoj.schlmgr.ui.shell.TopBarNav
import cz.litoj.schlmgr.ui.shell.pickExplorerMenu
import cz.litoj.schlmgr.ui.viewmodel.ActionConfig
import cz.litoj.schlmgr.ui.viewmodel.TopActionConfig
import cz.litoj.schlmgr.ui.viewmodel.ExplorerViewModel
import cz.litoj.schlmgr.ui.viewmodel.InfoBar
import cz.litoj.schlmgr.ui.viewmodel.SearchUi
import cz.litoj.schlmgr.ui.viewmodel.explorerMenu

/** The header of an armed paste, where search ends first and another press cancels the paste. */
@Composable
fun ExplorerPasteHeader(
	viewModel: ExplorerViewModel<*>,
	settings: Settings,
	userMessages: UserMessages,
	title: String,
	onCancel: () -> Unit,
	enabled: Boolean = true,
	blockedReason: Int = 0,
) {
	val state by viewModel.state.collectAsStateWithLifecycle()
	val query by viewModel.query.collectAsStateWithLifecycle()
	val fieldOpen = state.searchUi != SearchUi.OFF
	val searchBlockedReason = viewModel.searchBlockedReason
	BoxWithConstraints(Modifier.fillMaxWidth()) {
		TopBar {
			TopBarNav(
				userMessages = userMessages,
				up = true,
				onNavigate = { if (fieldOpen) viewModel.cancelSearch() else onCancel() },
				enabled = enabled,
				blockedReason = blockedReason,
				contentDescription = stringResource(R.string.back),
			)
			ExplorerSearchControls(
				userMessages = userMessages,
				title = title,
				query = query,
				fieldOpen = fieldOpen,
				searchBlockedReason = searchBlockedReason,
				entries = explorerMenu(
					viewModel.menuKind, selecting = false, singleSelected = false,
					ActionConfig.load(settings), TopActionConfig.load(settings),
					filterActive = (state.info as? InfoBar.Search)?.criteria?.isNotEmpty() == true,
					searchBlockedReason = searchBlockedReason,
					selectAllBlockedReason = R.string.unavailable_paste_armed,
				),
				width = this@BoxWithConstraints.maxWidth,
				onOpenSearch = { viewModel.openSearchField() },
				onQueryChange = viewModel::onQueryChange,
				onQuerySubmit = viewModel::onQuerySubmit,
				onDismissSearch = viewModel::dismissSearch,
				onMenuPick = { pickExplorerMenu(viewModel, it) },
			)
		}
	}
}
