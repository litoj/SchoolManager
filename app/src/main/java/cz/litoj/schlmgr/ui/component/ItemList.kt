package cz.litoj.schlmgr.ui.component

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cz.litoj.schlmgr.R
import cz.litoj.schlmgr.app.SystemAnimation
import cz.litoj.schlmgr.ui.viewmodel.ExplorerRowVariant
import cz.litoj.schlmgr.ui.viewmodel.ItemListState
import cz.litoj.schlmgr.ui.viewmodel.ItemRow
import cz.litoj.schlmgr.ui.viewmodel.RowView
import cz.litoj.schlmgr.ui.viewmodel.RowKind
import cz.litoj.schlmgr.ui.viewmodel.StaticRow
import cz.litoj.schlmgr.ui.viewmodel.selectedRows
import cz.litoj.schlmgr.ui.viewmodel.TranslationLine
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import kotlin.math.roundToInt

/**
 * User-intent callbacks for the explorer list.
 * - defaults let previews and partial hosts provide only what they need.
 * - every callback names the row by its index in the shown list, like the drag and select ones.
 * - the host owns the rows, so the list hands over a slot and never a row object.
 */
class ItemListCallbacks(
	/** A tap on a row opens a container or flips a word, and the screen dispatches it. */
	val onItemClick: (Int) -> Unit = {},
	/**
	 * The closing tap of a double, the list consumes it and no row sees it.
	 * - the explorer flips every word and translation row to the side
	 * opposite the majority.
	 */
	val onItemDoubleTap: () -> Unit = {},
	/** The position number of a row tapped, the host selects the row or gathers it. */
	val onItemPositionClick: (Int) -> Unit = {},
	/**
	 * A long-press on a row starts its selection, and a selected row keeps it.
	 * - the same press may then drag a range or move every selected row.
	 * - the directory jump of a search hit lives in the more menu.
	 */
	val onItemLongClick: (Int) -> Unit = {},
	/** Info icon tapped. Hosts traditionally open the text popup with the description. */
	val onInfo: (Int) -> Unit = {},
	/** Reference icon tapped. The screen navigates to the source of the referenced row. */
	val onReference: (Int) -> Unit = {},
	/** Info icon of an inner line of a flipped row, which opens its own description popup. */
	val onInnerInfo: (Int, TranslationLine) -> Unit = { _, _ -> },
	/** A drag-select covered the rows from..to, 0-based and inclusive. */
	val onSelectRange: (Int, Int) -> Unit = { _, _ -> },
	/** A number drag applies one selection state from its press to the covered range. */
	val onSelectRangeTo: (Int, Int, Boolean) -> Unit = { _, _, _ -> },
	/** A drag-select ended, so its selection becomes the new baseline. */
	val onSelectEnd: () -> Unit = {},
	/**
	 * A reorder drag ended, so the host moves every selected row to the insert slot.
	 * - the callback carries the pressed row and the slot among the remaining rows.
	 * - false means the order stayed, so no persist follows.
	 */
	val onReorderMove: (Int, Int) -> Boolean = { _, _ -> false },
	/**
	 * A reorder drag changed the order, so persist it and end the selection.
	 */
	val onReorderDrop: () -> Unit = {},
	/**
	 * A pull down at the very top of the list, where the host opens its search field.
	 * - true when the field opened now, so a reverse can take it back.
	 */
	val onTopPull: () -> Boolean = { false },
	/** The pull reversed before the lift, so the host closes the field this pull opened. */
	val onTopPullReversed: () -> Unit = {},
	/**
	 * A reorder long-press holds the finger down, so the host hides its strip until the lift.
	 * - a selection press never holds, so its strip shows at once.
	 */
	val onPressHeld: (Boolean) -> Unit = {},
)

/**
 * The press-to-drag handoff, owned by [ItemList].
 * - a long press or the position number arms a mode, see [arm].
 * - the drag claims it with [claim], and the gesture end clears it with [reset].
 * - a plain holder, not Compose state, so no step recomposes.
 */
internal data class ClaimedListDrag(
	val index: Int,
	val mode: ListDragMode,
	val selectTo: Boolean? = null,
)

internal class LongPressDragHandler {
	private var index: Int = -1
	private var mode: ListDragMode = ListDragMode.None
	// a number press owns the finger at once, so its moves never scroll the list
	private var holdsMoves: Boolean = false
	private var selectTo: Boolean? = null
	private var dragClaimed = false

	val isArmed: Boolean get() = index >= 0

	/** True while the armed press came from the position number rather than a long press. */
	val consumesMoves: Boolean get() = index >= 0 && holdsMoves

	/** A claimed action outlives gesture cleanup, so its release cannot become another tap. */
	val suppressTap: Boolean get() = dragClaimed

	fun arm(index: Int, mode: ListDragMode, holdsMoves: Boolean = false, selectTo: Boolean? = null) {
		this.index = index
		this.mode = mode
		this.holdsMoves = holdsMoves
		this.selectTo = selectTo
		dragClaimed = false
	}

	/**
	 * Null when no press is waiting, otherwise the row and its snapshotted mode.
	 */
	fun claim(): ClaimedListDrag? {
		if (index < 0) return null
		val claimed = ClaimedListDrag(index, mode, selectTo)
		dragClaimed = true
		index = -1
		holdsMoves = false
		selectTo = null
		return claimed
	}

	fun reset() {
		index = -1
		mode = ListDragMode.None
		holdsMoves = false
		selectTo = null
	}
}

private val DoubleTapSpan = 32.dp

/**
 * Classifies a tap as the second of a double by time and place.
 * - the place decides, since a flip may shrink the row and move another word under the finger.
 * - the previous tap must have hit a word, a chapter or note never opens a double.
 */
internal class DoubleTapDetector(private val spanPx: Float, private val windowMs: Long) {

	private var lastPosition = Offset.Zero
	private var lastAt = 0L
	private var lastWasWord = false
	private var downPosition = Offset.Zero
	private var downAt = 0L
	private var downWasWord = false
	private var candidate = false
	private var moved = false

	/** Arms a pair from the previous completed tap, without consuming its down. */
	fun onDown(position: Offset, at: Long, isWord: Boolean) {
		candidate = lastWasWord && at - lastAt <= windowMs && (position - lastPosition).getDistance() <= spanPx
		downPosition = position
		downAt = at
		downWasWord = isWord
		moved = false
	}

	fun onMove(position: Offset) {
		if ((position - downPosition).getDistance() > spanPx) moved = true
	}

	/** Reports a completed double, whose caller consumes the second release. */
	fun onUp(position: Offset, at: Long): Boolean {
		val validTap = !moved && at - downAt <= windowMs
		val closes = candidate && validTap && at - lastAt <= windowMs
		candidate = false
		moved = false
		if (closes) reset()
		else {
			lastPosition = position
			lastAt = at
			lastWasWord = downWasWord && validTap
		}
		return closes
	}

	/** Cancels the current press and drops the previous tap. */
	fun onCancel() = reset()

	/** A content change must not pair taps from the list before it. */
	fun reset() {
		lastAt = 0L
		lastWasWord = false
		candidate = false
		moved = false
	}
}

/**
 * The drag of a long-press: a selected row moves an ordered list, any other row selects.
 * - a list without an order only ever selects, since its rows have no place to move to.
 */
internal fun listDragMode(
	reorderable: Boolean,
	pressedSelected: Boolean,
): ListDragMode = if (reorderable && pressedSelected) ListDragMode.Reorder else ListDragMode.Select

/**
 * One keyed [Item] per row, where the selection is the background of the row.
 */
@Composable
fun ItemList(
	state: ItemListState,
	callbacks: ItemListCallbacks,
	modifier: Modifier = Modifier,
	/** The screen can persist a manual order, so a drag of a selected row moves it. */
	reorderable: Boolean = false,
	/** The list state of the owning screen, kept so it can watch the scroll. */
	listState: LazyListState = rememberLazyListState(),
) {
	// maxPosition decides the one width every position cell takes, so all row numbers line up.
	// the view model maintains it per change, and it is measured once, not per row.
	val positionWidth = positionColumnWidth(
		state.maxPosition,
		state.variant,
	)
	val density = LocalDensity.current
	val pending = remember { LongPressDragHandler() }
	// the reorder proxy rides the finger while every row keeps its place
	var dragOver by remember { mutableStateOf<DragOver?>(null) }
	var listSize by remember { mutableStateOf(IntSize.Zero) }
	val dragModifier = Modifier.rememberListDragModifier(
		listState = listState,
		contentStep = state.contentStep,
		pending = pending,
		selectedOf = { anchor -> selectedRows(state.items.map { it.selected }, anchor) },
		onSelectRange = callbacks.onSelectRange,
		onSelectRangeTo = callbacks.onSelectRangeTo,
		onSelectEnd = callbacks.onSelectEnd,
		onGestureEnd = {
			dragOver = null
			callbacks.onPressHeld(false)
		},
		onReorderStart = { anchor, press ->
			val moving = selectedRows(state.items.map { it.selected }, anchor)
			dragOver = DragOver(moving, press, null)
		},
		onReorderStep = { anchor, finger, target ->
			dragOver = dragOver?.copy(finger = finger, target = target)
				?: DragOver(
					selectedRows(state.items.map { it.selected }, anchor), finger, target)
		},
		onReorderDrop = { anchor, target ->
			dragOver = null
			// the order decides whether the drop persists, so a round trip stays a selection
			if (target != null && callbacks.onReorderMove(anchor, target)) {
				callbacks.onReorderDrop()
			}
		},
	)
	val pullModifier = Modifier.rememberTopPullModifier(
		listState, callbacks.onTopPull, callbacks.onTopPullReversed)
	// the setting rebuilds the detector, its change applies to the next gesture
	val doubleTap = remember(density, ItemRow.doubleTapMs) {
		DoubleTapDetector(with(density) { DoubleTapSpan.toPx() }, ItemRow.doubleTapMs.toLong())
	}
	val onDoubleTap by rememberUpdatedState(callbacks.onItemDoubleTap)
	val selectionActive by rememberUpdatedState(state.selectionActive)
	// a structural change moves the rows, so a stale arm would act on the wrong ones.
	// - the key is the content step, since a selection remap keeps the arm the press just set.
	// - the taps of two different lists must not pair into a double.
	LaunchedEffect(state.contentStep) {
		pending.reset()
		doubleTap.reset()
	}
	val tapModifier = Modifier.pointerInput(doubleTap) {
		awaitEachGesture {
			val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
			// the row under the tap decides the kind, a chapter or note never opens a double
			val open = rowAt(listState, down.position.y)
			val onWord = open?.contentType == RowKind.WORD || open == null
			if (!selectionActive) doubleTap.onDown(down.position, down.uptimeMillis, onWord)
			while (true) {
				val event = awaitPointerEvent(PointerEventPass.Initial)
				val change = event.changes.firstOrNull { it.id == down.id } ?: continue
				if (!change.pressed) {
					if (change.changedToUp()) {
						if (doubleTap.onUp(change.position, change.uptimeMillis) && !selectionActive) {
							// the completed double takes the second release, so the row sees one tap
							change.consume()
							onDoubleTap()
						}
					} else doubleTap.onCancel()
					break
				}
				doubleTap.onMove(change.position)
			}
		}
	}
	Box(modifier.onSizeChanged { listSize = it }) {
	LazyColumn(Modifier.fillMaxSize().then(dragModifier).then(pullModifier).then(tapModifier), state = listState) {
		itemsIndexed(
			state.items,
			key = { _, item -> item.key },
			// recycling pools per row kind, so a reused composition keeps its type icon.
			// otherwise it would re-resolve the resource of another kind.
			contentType = { _, item -> item.kind },
		) { index, item ->
			Item(
				item = item,
				onClick = { callbacks.onItemClick(index) },
				// the press acts at once, because a selection starts immediately.
				// it snapshots the drag mode, which [rememberListDragModifier] then claims.
				onLongClick = {
					// a selected row moves the order, any other row starts a range
					val mode = listDragMode(reorderable, item.selected)
					// the haptic rides on the long-press of combinedClickable
					pending.arm(index, mode)
					// the row shows selected at once, and a range press lets the strip follow
					callbacks.onItemLongClick(index)
					if (mode == ListDragMode.Reorder) callbacks.onPressHeld(true)
				},
				// a deferred number tap toggles on release, once the gesture has not claimed a drag
				onPositionClick = if (reorderable && !state.selectionActive) null
				else { { if (!pending.suppressTap) callbacks.onItemPositionClick(index) } },
				positionDragConsumesDown = reorderable && !state.selectionActive,
				onPositionDragStart = if (reorderable && !state.selectionActive) {
					{
						pending.arm(index, ListDragMode.Reorder, holdsMoves = true)
						callbacks.onItemPositionClick(index)
					}
				} else {
					{
						pending.arm(index, ListDragMode.Select, holdsMoves = true, selectTo = !item.selected)
					}
				},
				descVisible = !state.pickerMode,
				variant = state.variant,
				positionWidth = positionWidth,
				// every row keeps the placement spring.
				// - a reorder moves rows between slots and the spring slides them there.
				// - the size spring grows the box of a row whose height changed.
				// - the layout derives the offsets below it from that box.
				// - no placement animation can move a row entering at the edge.
				modifier = Modifier
					// no fade at either end: a row appears and leaves with its content whole,
					// so a fast scroll never shimmers over the rows it passes
					.animateItem(fadeInSpec = null, placementSpec = RowPlacementSpec, fadeOutSpec = null)
					.animateContentSize(animationSpec = RowSizeSpec),
				infoAction = if (!state.pickerMode && item.description.isNotEmpty() && !ItemRow.showsDescription(item.description)) {
					{ InfoActionIcon(item.name) { callbacks.onInfo(index) } }
				} else null,
				// a reference row jumps to its home from wherever it shows
				referenceAction = if (!state.pickerMode && item.hasSource) {
					{ ReferenceActionIcon { callbacks.onReference(index) } }
				} else null,
				onInnerInfo = if (!state.pickerMode) {
					{ line -> callbacks.onInnerInfo(index, line) }
				} else null,
				pulseStep = state.pulse?.takeIf { it.index == index }?.step,
			)
		}
	}
	val drag = dragOver
	if (drag != null) {
		val width = with(density) { DragProxyWidth.toPx() }
		val height = with(density) { DragProxyHeight.toPx() }
		val gap = with(density) { DragProxyGap.toPx() }
		DragSelectionProxy(
			drag.moving.size,
			Modifier.offset {
				val x = (drag.finger.x - width / 2)
					.coerceIn(0f, (listSize.width - width).coerceAtLeast(0f))
				val y = (drag.finger.y - height - gap)
					.coerceIn(0f, (listSize.height - height).coerceAtLeast(0f))
				IntOffset(x.roundToInt(), y.roundToInt())
			},
		)
	}
	// the drop marker: the row boundary where the moved selection lands on release
	val target = drag?.target
	if (drag != null && target != null) {
		// the selected rows leave their slots, so the boundary sits at the next remaining row
		val remaining = state.items.indices.filter { it !in drag.moving }
		val boundary = remaining.getOrNull(target) ?: state.items.size
		Box(
			Modifier
				// the row position reads in placement, since the layout info must not compose
				.offset {
					val info = listState.layoutInfo.visibleItemsInfo
					val row = info.firstOrNull { it.index == boundary }
					val y = when {
						row != null -> row.offset
						boundary <= (info.firstOrNull()?.index ?: 0) -> 0
						else -> info.lastOrNull()?.let { it.offset + it.size } ?: 0
					}
					IntOffset(0, y)
				}
				.fillMaxWidth()
				.height(2.dp)
				.background(colorResource(R.color.colorPrimaryHeader))
				.testTag(DropMarkerTag),
		)
	}
	}
}

/**
 * The separate object that rides the finger while every selected row keeps its place.
 * - stacked sheets tell a multiple selection apart from one row.
 * - the count names the exact number.
 */
@Composable
private fun DragSelectionProxy(count: Int, modifier: Modifier = Modifier) {
	val shape = RoundedCornerShape(4.dp)
	Box(modifier.width(DragProxyWidth).height(DragProxyHeight)) {
		repeat(2) { layer ->
			Box(
				Modifier
					.fillMaxSize()
					.offset(x = (2 * (layer + 1)).dp, y = (-2 * (layer + 1)).dp)
					.background(ExplorerColors.paletteBackground, shape)
					.border(1.dp, ExplorerColors.header, shape),
			)
		}
		Box(
			Modifier
				.fillMaxSize()
				.background(ExplorerColors.paletteBackground, shape)
				.border(2.dp, ExplorerColors.header, shape),
			contentAlignment = Alignment.Center,
		) {
			Text(
				pluralStringResource(R.plurals.progress_items, count, count),
				fontSize = 12.sp,
				color = ExplorerColors.body,
			)
		}
	}
}

private val DragProxyWidth = 104.dp
private val DragProxyHeight = 34.dp
/** Keeps the proxy above the finger, so it covers no row under the touch. */
private val DragProxyGap = 8.dp
/** The drop marker's tag, so a test can see whether a release would move the run. */
private const val DropMarkerTag = "reorder_target"

/**
 * The floating reorder drag: the selected rows move as one while the list stays.
 * - [moving] holds every selected row in shown order.
 * - [finger] places the proxy, which alone moves during the drag.
 * - [target] is the boundary among the remaining rows, null before a step.
 */
private data class DragOver(
	val moving: List<Int>,
	val finger: Offset,
	val target: Int?,
)

/**
 * Reveals the last row of the list whenever [ItemListState.scrollToBottom] asks.
 * - a row already on the screen is revealed by the insert itself, so nothing moves.
 * - the phone's animation setting decides: an off setting places the list at once.
 * - a viewport resize lets only stable bounds start or continue a reveal.
 * - the counter is consumed across recreations, so a rotation never replays
 *   a scroll that the import already asked for.
 */
@Composable
internal fun ListEndReveal(listState: ItemListState, scrollState: LazyListState) {
	var revealed by rememberSaveable { mutableIntStateOf(0) }
	val context = LocalContext.current
	val viewportBounds by remember(scrollState) {
		derivedStateOf {
			scrollState.layoutInfo.viewportStartOffset to scrollState.layoutInfo.viewportEndOffset
		}
	}
	LaunchedEffect(listState.scrollToBottom, viewportBounds) {
		// a fresh view model restarts its counter, so the remembered level must follow
		if (listState.scrollToBottom < revealed) revealed = listState.scrollToBottom
		if (listState.scrollToBottom <= revealed || listState.items.isEmpty()) return@LaunchedEffect
		// a resize restarts this wait, so only stable viewport bounds start a reveal
		withFrameNanos { }
		val last = listState.items.lastIndex
		if (scrollState.shownWhole(last)) {
			revealed = listState.scrollToBottom
			return@LaunchedEffect
		}
		if (SystemAnimation.enabled(context)) scrollState.animateScrollToItem(last)
		else scrollState.scrollToItem(last)
		revealed = listState.scrollToBottom
	}
}

/** Whether the row already stands whole inside the screen, so a reveal would move nothing. */
private fun LazyListState.shownWhole(index: Int): Boolean {
	val row = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index } ?: return false
	return row.offset >= layoutInfo.viewportStartOffset &&
		row.offset + row.size <= layoutInfo.viewportEndOffset
}

/**
 * The move springs of the rows, quick and without a bounce.
 * - they are not the stock StiffnessMediumLow glide that animateItem and animateContentSize use.
 */
private val RowPlacementSpec = spring<IntOffset>(
	stiffness = Spring.StiffnessMedium,
	dampingRatio = 1f,
)

/** The visible row at the y position, or null over the empty part of the list. */
private fun rowAt(list: LazyListState, y: Float) =
	list.layoutInfo.visibleItemsInfo.firstOrNull { y >= it.offset && y < it.offset + it.size }

private val RowSizeSpec = spring<IntSize>(
	stiffness = Spring.StiffnessMedium,
	dampingRatio = 1f,
)

@Composable
internal fun InfoActionIcon(name: String, onClick: () -> Unit) {
	ActionIcon(R.drawable.ic_desc_popup, onClick, R.string.action_show_description, arrayOf(name))
}

@Composable
internal fun ReferenceActionIcon(onClick: () -> Unit) {
	ActionIcon(R.drawable.ic_ref, onClick, R.string.more_go_to)
}

@Composable
private fun ActionIcon(res: Int, onClick: () -> Unit, description: Int? = null, args: Array<out Any> = emptyArray()) {
	val label = if (description != null) stringResource(description, *args) else null
	Image(
		painterResource(res),
		contentDescription = label,
		modifier = Modifier
			.size(IconSize)
			.clickable(onClick = onClick),
	)
}

@Composable
private fun ItemListPreview() {
	// previews render sample rows, since no controller stands behind them
	val items = listOf(
		StaticRow("s1", 1, "Mathematics", "school subject", RowKind.SUBJECT,
			64, isReference = false, selected = false),
		StaticRow("s2", 2, "Imported subject", "", RowKind.SUBJECT,
			50, isReference = false, selected = false),
		StaticRow("c1", 3, "Integrals", "", RowKind.CHAPTER,
			-1, isReference = false, selected = false),
		StaticRow("w1", 4, "das Haus", "podstatné jméno", RowKind.WORD,
			100, isReference = false, selected = true),
		StaticRow("r1", 5, "see: Algebra", "", RowKind.WORD,
			-1, isReference = true, selected = false),
	)
	Column(Modifier.fillMaxSize()) {
		// descriptions stay on the default of the live setting.
		// a preview must not mutate process-global state that other previews read
		ItemList(
			ItemListState(items = items, maxPosition = items.size),
			ItemListCallbacks(),
			modifier = Modifier.weight(1f),
		)
		ItemList(
			ItemListState(items = items, maxPosition = items.size, pickerMode = true,
				variant = ExplorerRowVariant.Browse),
			ItemListCallbacks(),
			modifier = Modifier.weight(1f),
		)
	}
}
