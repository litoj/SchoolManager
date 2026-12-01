package cz.litoj.schlmgr.ui.screen.settings

import androidx.annotation.ColorRes

import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.key
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import cz.litoj.schlmgr.R
import cz.litoj.schlmgr.ui.component.ActionStripHeight
import cz.litoj.schlmgr.ui.component.DefaultTextColor
import cz.litoj.schlmgr.ui.component.EdgeZone
import cz.litoj.schlmgr.ui.component.FrameMillis
import cz.litoj.schlmgr.ui.component.IconSize
import cz.litoj.schlmgr.ui.component.ScrollStep
import cz.litoj.schlmgr.ui.component.scrollStep
import cz.litoj.schlmgr.ui.shell.TopBarSizes
import cz.litoj.schlmgr.ui.viewmodel.ACTION_SLOT_RATIO
import cz.litoj.schlmgr.ui.viewmodel.ActionConfig
import cz.litoj.schlmgr.ui.viewmodel.SettingsState
import cz.litoj.schlmgr.ui.viewmodel.SelectionAction
import cz.litoj.schlmgr.ui.viewmodel.actionLayout
import cz.litoj.schlmgr.ui.viewmodel.description
import cz.litoj.schlmgr.ui.viewmodel.icon
import cz.litoj.schlmgr.ui.viewmodel.label
import kotlin.math.abs
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Composable
internal fun SelectionBarEditor(
	state: SettingsState,
	scrollState: ScrollState? = null,
	viewportTop: Float = 0f,
) {
	BoxWithConstraints(Modifier.fillMaxWidth()) {
		val config = ActionConfig(state.selectionOrder)
		val browseBar = config.bar(
			false,
			actionLayout(config.actionCount(false), maxWidth, slotWidth = ActionStripHeight * ACTION_SLOT_RATIO).direct,
		).toSet()
		val searchBar = config.bar(
			true,
			actionLayout(config.actionCount(true), maxWidth, slotWidth = ActionStripHeight * ACTION_SLOT_RATIO).direct,
		).toSet()
		ActionOrderEditor(
			actions = state.selectionOrder,
			onMove = state::moveSelectionAction,
			iconOf = { it.icon }, labelOf = { it.label }, descriptionOf = { it.description },
			tagOf = { "action_${it.name}" },
			highlighted = { it in browseBar || it in searchBar },
			placementOf = { placementOf(it, browseBar, searchBar) },
			scrollState = scrollState,
			viewportTop = viewportTop,
		)
	}
}

@Composable
internal fun TopBarEditor(
	state: SettingsState,
	scrollState: ScrollState? = null,
	viewportTop: Float = 0f,
) {
	BoxWithConstraints(Modifier.fillMaxWidth()) {
		val direct = state.topOrder.take(
			actionLayout(
				state.topOrder.size, maxWidth,
				reservedWidth = TopBarSizes.reserved(pinned = 1), slotWidth = TopBarSizes.action,
			).direct,
		).toSet()
		ActionOrderEditor(
			actions = state.topOrder,
			onMove = state::moveTopAction,
			iconOf = { it.icon }, labelOf = { it.label }, descriptionOf = { it.description },
			tagOf = { "action_${it.name}" },
			highlighted = { it in direct },
			placementOf = {
				stringResource(if (it in direct) R.string.setts_place_top else R.string.setts_place_more)
			},
			scrollState = scrollState,
			viewportTop = viewportTop,
		)
	}
}

/** One drag editor for both orders, with placement labels supplied by each action family. */
@Composable
private fun <T> ActionOrderEditor(
	actions: List<T>,
	onMove: (Int, Int) -> Unit,
	iconOf: (T) -> Int,
	labelOf: (T) -> Int,
	descriptionOf: (T) -> Int,
	tagOf: (T) -> String,
	highlighted: (T) -> Boolean,
	placementOf: @Composable (T) -> String,
	scrollState: ScrollState?,
	viewportTop: Float,
) {
	var dragging by remember { mutableStateOf<T?>(null) }
	var fingerY by remember { mutableFloatStateOf(0f) }
	var grabOffset by remember { mutableFloatStateOf(0f) }
	val rowBounds = remember { mutableMapOf<Int, Rect>() }
	val haptic = LocalHapticFeedback.current
	val currentActions by rememberUpdatedState(actions)
	val armed = remember { ArmedSettingDrag<T>() }
	val scope = rememberCoroutineScope()
	val edge = with(LocalDensity.current) { EdgeZone.toPx() }
	val speed = with(LocalDensity.current) { ScrollStep.toPx() }
	val slop = LocalViewConfiguration.current.touchSlop
	val longPressTimeout = LocalViewConfiguration.current.longPressTimeoutMillis
	var editorTop by remember { mutableFloatStateOf(0f) }
	fun middleOf(index: Int): Float =
		rowBounds[index]?.let { (it.top + it.bottom) / 2f } ?: 0f

	/** The floating row sits at the finger, keeping the grabbed spot under it. */
	fun draggedOffset(action: T): Float {
		val slot = currentActions.indexOf(action).takeIf { it >= 0 } ?: return 0f
		val top = rowBounds[slot]?.top ?: return 0f
		return fingerY - grabOffset - top
	}

	/** The insertion slot among the other rows, where the finger passed their middles. */
	fun insertAt(dragged: T): Int {
		val from = currentActions.indexOf(dragged)
		return currentActions.indices.count { it != from && middleOf(it) < fingerY }
	}

	/** The row the insertion line stands before, null for after the last row. */
	fun lineBefore(dragged: T): Int? {
		val from = currentActions.indexOf(dragged)
		return currentActions.indices.firstOrNull { it != from && middleOf(it) >= fingerY }
	}

	fun endDrag() {
		val dragged = dragging ?: return
		// the list moved nothing during the drag, so the drop lands the one move
		val from = currentActions.indexOf(dragged)
		val to = insertAt(dragged)
		if (to != from) onMove(from, to)
		dragging = null
	}

	fun startDrag(action: T, yInRow: Float) {
		armed.readyJob?.cancel()
		armed.readyJob = null
		val index = currentActions.indexOf(action)
		dragging = action
		grabOffset = yInRow
		fingerY = (rowBounds[index]?.top ?: 0f) + yInRow
		haptic.performHapticFeedback(HapticFeedbackType.LongPress)
	}

	fun startAutoScroll() {
		val scroll = scrollState ?: return
		if (scroll.viewportSize <= 0) return
		armed.autoScroll?.cancel()
		armed.autoScroll = scope.launch {
			while (isActive) {
				val dy = scrollStep(fingerY - viewportTop, scroll.viewportSize.toFloat(), edge, speed)
				if (dy != 0f) scroll.scrollBy(dy)
				delay(FrameMillis)
			}
		}
	}

	fun stopAutoScroll() {
		armed.autoScroll?.cancel()
		armed.autoScroll = null
	}

	fun armLongPress() {
		armed.readyJob?.cancel()
		armed.readyJob = scope.launch {
			delay(longPressTimeout)
			val action = armed.action ?: return@launch
			if (armed.scrollOwned) return@launch
			startDrag(action, armed.y)
		}
	}

	val dragged = dragging
	val lineBeforeIndex = dragged?.let(::lineBefore)
	val lineAtEnd = dragged != null && lineBeforeIndex == null

	Column(
		Modifier
			.fillMaxWidth()
			.onGloballyPositioned { editorTop = it.positionInRoot().y }
			.pointerInput(slop) {
				awaitEachGesture {
					val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
					var started = false
					var released = false
					armed.scrollOwned = false
					try {
					while (true) {
						val event = awaitPointerEvent(PointerEventPass.Initial)
						val change = event.changes.firstOrNull { it.id == down.id } ?: break
						if (armed.scrollOwned) {
							if (!change.pressed) break
							continue
						}
						if (!change.pressed) {
							released = change.changedToUp()
							break
						}
						val action = armed.action
						val moved = abs(change.position.y - down.position.y) > slop
						val heldLongEnough = change.uptimeMillis - down.uptimeMillis >= longPressTimeout
						if (!started && dragging == null && action != null && moved && (armed.immediate || heldLongEnough)) {
							startDrag(action, armed.y)
							startAutoScroll()
						}
						if (!started && dragging != null) {
							started = true
							startAutoScroll()
						}
						if (started) {
							change.consume()
							fingerY = editorTop + change.position.y
						} else {
							val finalEvent = awaitPointerEvent(PointerEventPass.Final)
							// a scroll claimed by an earlier move still owns the gesture after its edge
							armed.scrollOwned = finalEvent.changes.firstOrNull { it.id == down.id }?.isConsumed == true
							if (armed.scrollOwned) {
								armed.readyJob?.cancel()
								stopAutoScroll()
								dragging = null
							}
						}
					}
					} finally {
						stopAutoScroll()
						armed.readyJob?.cancel()
						armed.readyJob = null
						if (released) endDrag() else dragging = null
						armed.action = null
					}
				}
			},
	) {
		currentActions.forEachIndexed { index, action ->
			if (lineBeforeIndex == index) InsertionLine()
			key(tagOf(action)) {
				ActionSettingRow(
					icon = iconOf(action), label = labelOf(action), description = descriptionOf(action),
					tint = if (highlighted(action)) colorResource(R.color.colorSelectedRow) else Color.Transparent,
					placement = placementOf(action),
					tag = tagOf(action),
					index = index,
					lastIndex = currentActions.lastIndex,
					dragged = dragging == action,
					offset = if (dragging == action) ({ draggedOffset(action) }) else ({ 0f }),
					onBounds = { rowBounds[index] = it },
					onRowPress = { y ->
						if (dragging == null) {
							armed.action = action
							armed.y = y
							armed.immediate = false
							armLongPress()
						}
					},
					onDragArm = { y ->
						if (dragging == null) {
							armed.action = action
							armed.y = y
							armed.immediate = true
						}
					},
					onMove = { destination -> onMove(index, destination) },
				)
			}
		}
		if (lineAtEnd) InsertionLine()
		Divider(R.color.colorDivider)
	}
}

/** The pressed icon owns no rendering, so recomposition cannot reset its pending gesture. */
private class ArmedSettingDrag<T>(
	var action: T? = null,
	var y: Float = 0f,
	var autoScroll: Job? = null,
	var readyJob: Job? = null,
	var immediate: Boolean = false,
	var scrollOwned: Boolean = false,
)

/** The strips that show one action, which the row names at its end. */
@Composable
private fun placementOf(
	action: SelectionAction,
	browseBar: Set<SelectionAction>,
	searchBar: Set<SelectionAction>,
): String = stringResource(
	when {
		action in browseBar && action in searchBar -> R.string.setts_place_both
		action in browseBar -> R.string.setts_place_browse
		action in searchBar -> R.string.setts_place_search
		else -> R.string.setts_place_more
	},
)

/** One action row, with the drag gesture and the strip presentation. */
@Composable
private fun ActionSettingRow(
	icon: Int,
	label: Int,
	description: Int,
	tint: Color,
	tag: String,
	index: Int,
	lastIndex: Int,
	dragged: Boolean,
	offset: () -> Float,
	onBounds: (Rect) -> Unit,
	onRowPress: (Float) -> Unit,
	onDragArm: (Float) -> Unit,
	onMove: (Int) -> Unit,
	placement: String,
) {
	// the row keeps its gesture handler across reorders, so the callback reads current state
	val currentArm by rememberUpdatedState(onDragArm)
	val currentRowPress by rememberUpdatedState(onRowPress)
	val moveEarlier = stringResource(R.string.action_move_earlier)
	val moveLater = stringResource(R.string.action_move_later)
	Row(
		Modifier
			.fillMaxWidth()
			.testTag(tag)
			// positionInRoot stays unclipped, so a row scrolled out still reports its place
			.onGloballyPositioned { onBounds(Rect(0f, it.positionInRoot().y, 1f, it.positionInRoot().y + it.size.height)) }
			// the dragged row draws over every sibling and rides the finger
			.zIndex(if (dragged) 1f else 0f)
			.graphicsLayer {
				alpha = if (dragged) 0.55f else 1f
				translationY = offset()
			}
			.background(tint)
			.pointerInput(tag) {
				awaitEachGesture {
					val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
					currentRowPress(down.position.y)
				}
			}
			.semantics {
				customActions = buildList {
					if (index > 0) add(CustomAccessibilityAction(moveEarlier) {
						onMove(index - 1)
						true
					})
					if (index < lastIndex) add(CustomAccessibilityAction(moveLater) {
						onMove(index + 1)
						true
					})
				}
			}
			.padding(horizontal = 5.dp, vertical = 2.dp),
		verticalAlignment = Alignment.CenterVertically,
	) {
		Image(
			painterResource(icon),
			contentDescription = null,
			// the icon follows the row text, so no accent makes it faint
			colorFilter = ColorFilter.tint(DefaultTextColor),
			modifier = Modifier
				.size(IconSize)
				.testTag("reorder_icon_$tag")
				.pointerInput(tag) {
					awaitEachGesture {
						val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
						down.consume()
						currentArm(down.position.y)
					}
				},
		)
		Column(
			Modifier
				.weight(1f)
				.padding(start = 5.dp),
		) {
			Text(
				stringResource(label),
				style = TextStyle(fontSize = 18.sp, color = DefaultTextColor),
			)
			Text(
				stringResource(description),
				style = TextStyle(fontSize = 13.sp, color = DefaultTextColor),
			)
		}
		Text(
			placement,
			Modifier.padding(start = 5.dp, end = 5.dp),
			style = TextStyle(fontSize = 11.sp, color = DefaultTextColor),
		)
	}
}

/** The drop marker: where the dragged row lands on release. */
@Composable
private fun InsertionLine() {
	Box(
		Modifier
			.fillMaxWidth()
			.padding(horizontal = 8.dp)
			.testTag("insertion_separator")
			.background(colorResource(R.color.colorPrimaryHeader))
			.height(2.dp),
	)
}

/** A hairline under the action rows. */
@Composable
private fun Divider(@ColorRes color: Int) {
	Box(
		Modifier
			.fillMaxWidth()
			.padding(horizontal = 8.dp)
			.background(colorResource(color))
			.height(1.dp),
	)
}
