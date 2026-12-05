package cz.litoj.schlmgr.ui.component

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import cz.litoj.schlmgr.R
import cz.litoj.schlmgr.ui.shell.TopBarSizes

/**
 * The top bar search field, fully stateless.
 * - the text mirrors the query of the screen, which decides what a dismissal means.
 * - an empty query closes the field, a written one keeps it with its results.
 * - a pause-driven hide reports nothing, since the user only left the app for a moment.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TopBarSearchField(
	value: String,
	onValueChange: (String) -> Unit,
	onSubmit: (String) -> Unit,
	onDismiss: () -> Unit,
	modifier: Modifier = Modifier,
	hint: String = stringResource(R.string.search),
	isKeyboardOwner: () -> Boolean = { true },
) {
	val keyboard = LocalSoftwareKeyboardController.current
	val focus = remember { FocusRequester() }
	val focusManager = LocalFocusManager.current
	LaunchedEffect(Unit) { focus.requestFocus() }
	// the system hides the keyboard on pause, which is no dismissal.
	// - the pause event drives the hide, so the flag is ahead of the inset change.
	var shown by remember { mutableStateOf(false) }
	var paused by remember { mutableStateOf(false) }
	val imeVisible = WindowInsets.isImeVisible
	val lifecycleOwner = LocalLifecycleOwner.current
	DisposableEffect(lifecycleOwner) {
		val observer = LifecycleEventObserver { _, event ->
			when (event) {
				Lifecycle.Event.ON_PAUSE -> paused = true
				Lifecycle.Event.ON_RESUME -> paused = false
				else -> {}
			}
		}
		lifecycleOwner.lifecycle.addObserver(observer)
		onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
	}
	LaunchedEffect(imeVisible) {
		if (!isKeyboardOwner()) {
			shown = false
			return@LaunchedEffect
		}
		if (imeVisible) {
			shown = true
		} else if (shown) {
			// a pause-driven hide keeps the field, the keyboard reopens on a tap
			if (paused || !lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
				return@LaunchedEffect
			shown = false
			// the focus leaves with the keyboard, so the cursor stops blinking
			// - a tap on the field returns both
			focusManager.clearFocus()
			// the query decides on the screen: an empty one closes, a written one keeps the field
			onDismiss()
		}
	}
	// bare on the toolbar and centered like the title, with inverted text.
	// - the cursor, handles and selection follow the text color.
	// - the green defaults would stay invisible on the green bar.
	val onBar = colorResource(R.color.colorOnHeader)
	val selection = TextSelectionColors(
		handleColor = onBar,
		backgroundColor = onBar.copy(alpha = 0.4f),
	)
	Row(
		modifier.defaultMinSize(minWidth = TopBarSizes.titleMin).fillMaxHeight(),
		verticalAlignment = Alignment.CenterVertically,
	) {
		CompositionLocalProvider(LocalTextSelectionColors provides selection) {
			WideTextField(
				value = value,
				onValueChange = onValueChange,
				fontSize = 17.sp,
				modifier = Modifier.weight(1f),
				style = BareTextFieldStyle(
					textColor = onBar,
					cursorColor = onBar,
					hintColor = colorResource(R.color.colorSearchHint),
					underline = false,
				),
				focusRequester = focus,
				imeAction = ImeAction.Search,
				hint = hint,
				onImeAction = {
					onSubmit(value)
					// the results are the point now, so drop the keyboard but keep the field
					keyboard?.hide()
				},
			)
		}
	}
}
