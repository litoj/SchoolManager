package cz.litoj.schlmgr.ui.component

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cz.litoj.schlmgr.R
import cz.litoj.schlmgr.ui.viewmodel.RowKind
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The floating New-action button, bottom right, a rounded square in the title bar colouring.
 * - the screen drives [visible] with the drag gesture, see [fabDragVisibility].
 * - a tap fans the [kinds] of the open screen into a circular palette.
 * - a drag to an icon or a click on it commits that kind.
 * - a standing palette splits its centre evenly between Import and an optional reference pick.
 * - a tap outside the icons closes the palette.
 *
 * @param onImport the import action offered at the centre of a standing palette
 */
@Composable
fun NewItemFab(
	kinds: List<RowKind>,
	visible: Boolean,
	onPick: (RowKind) -> Unit,
	onImport: () -> Unit,
	modifier: Modifier = Modifier,
	onReference: (() -> Unit)? = null,
) {
	if (kinds.isEmpty()) return
	// the center of the button in root coordinates, which the palette circles
	var center by remember { mutableStateOf(Offset.Zero) }
	var root by remember { mutableStateOf(Offset.Zero) }
	var pressed by remember { mutableStateOf(false) }
	// a hidden button reads as a dismissed palette, so the standing state ends with it
	var standing by remember(visible) { mutableStateOf(false) }
	var hovered by remember { mutableIntStateOf(-1) }
	val radius = with(LocalDensity.current) { PaletteRadius.toPx() }
	val smallDiameter = with(LocalDensity.current) { SecondaryFabSize.toPx() }
	val baseTilePx = with(LocalDensity.current) { SecondaryFabBase.toPx() }
	val importLift = with(LocalDensity.current) { ImportLabelLift.toPx() }
	val edgeShift = with(LocalDensity.current) { SecondaryEdgeShift.toPx() }
	val dragThreshold = with(LocalDensity.current) { DragThreshold.toPx() }
	val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
	val direction = if (rtl) -1f else 1f
	val newLabel = stringResource(R.string.fab_new)

	fun commit(index: Int) {
		standing = false
		onPick(kinds[index])
	}

	// the open palette owns the back key and closes instead of letting navigation run under it
	BackHandler(enabled = standing) { standing = false }

	Box(modifier.onGloballyPositioned { root = it.positionInRoot() }, contentAlignment = AbsoluteAlignment.TopLeft) {
		// a hidden button must not leave its palette floating.
		// so the icons follow the visibility of the button
		if ((pressed || standing) && visible) {
			if (standing && !pressed) {
				Box(
					Modifier.matchParentSize().clickable(
						interactionSource = remember { MutableInteractionSource() },
						indication = null,
					) { standing = false },
				)
			}
			kinds.forEachIndexed { i, kind ->
				val at = center - root + paletteOffset(i, kinds.size, radius, mirrored = rtl)
				PaletteChoice(
					icon = kind.iconRes,
					label = paletteLabel(kind),
					highlighted = i == hovered,
					modifier = Modifier.absoluteOffset {
						IntOffset(
							(at.x - PaletteLabelWidth.toPx() / 2).roundToInt(),
							(at.y - PaletteIconSize.toPx() / 2).roundToInt(),
						)
					},
					// the labels of the standing palette take plain taps too
					onClick = if (standing && !pressed) {
						{ commit(i) }
					} else null,
				)
			}
		}
		AnimatedVisibility(
			visible,
			modifier = Modifier.align(Alignment.BottomEnd),
			enter = fadeIn() + slideInVertically { it / 2 },
			exit = fadeOut() + slideOutVertically { it / 2 },
		) {
			Box(
				Modifier
					.padding(FabMargin)
					.size(FabSize)
					.shadow(if (standing) 0.dp else FabElevation, RoundedCornerShape(FabCorner))
					.background(
						if (standing) Color.Transparent else ExplorerColors.header,
						RoundedCornerShape(FabCorner),
					)
					.onGloballyPositioned {
						center = it.positionInRoot() +
							Offset(it.size.width / 2f, it.size.height / 2f)
					}
					// the kinds list is a fresh instance per caller recomposition.
					// the count is the stable key the gesture depends on
					.pointerInput(kinds.size) {
						awaitEachGesture {
							val down = awaitFirstDown(requireUnconsumed = false)
							down.consume()
							pressed = true
							hovered = -1
							var pick = -1
							var released = false
							try {
								while (true) {
									val change = nextChange(down.id) ?: continue
									if (!change.pressed) {
										released = change.changedToUp()
										if (released) pick = hovered
										break
									}
									change.consume()
									// the drag starts at the press point.
									// so only the movement counts, not the landing spot
									hovered = paletteHover(
										change.position.x - down.position.x,
										change.position.y - down.position.y,
										kinds.size,
										dragThreshold,
										mirrored = rtl,
									)
								}
							} finally {
								pressed = false
								hovered = -1
							}
							if (released) {
								if (pick >= 0) commit(pick)
								else if (standing) {
									// a centre tap only closes the standing palette
									standing = false
								} else standing = true
							}
						}
					},
			) {
				if (!standing) {
					Image(
						painterResource(R.drawable.ic_add),
						contentDescription = null,
						colorFilter = ColorFilter.tint(ExplorerColors.onHeader),
						modifier = Modifier.align(Alignment.Center).padding(IconPadding).fillMaxSize().semantics {
							this.contentDescription = newLabel
							onClick(label = newLabel) {
								standing = !standing
								true
							}
						},
					)
				}
			}
		}
		if (standing && visible) {
			val count = 1 + if (onReference != null) 1 else 0
			fun secondary(index: Int): Modifier {
				val base = secondaryOffset(index, count, kinds.size, radius, smallDiameter)
				val at = center - root + Offset(base.x * direction, base.y)
				// the tile grows upward, so its caption keeps the same baseline
				val anchorY = smallDiameter - baseTilePx / 2
				val lift = if (index == 0) importLift else 0f
				return Modifier.absoluteOffset {
					IntOffset(
						(at.x - edgeShift * direction - PaletteLabelWidth.toPx() / 2).roundToInt(),
						(at.y - anchorY - lift).roundToInt(),
					)
				}
			}
			PaletteChoice(
				icon = R.drawable.ic_download,
				label = R.string.more_import,
				highlighted = false,
				tileSize = SecondaryFabSize,
				tint = ExplorerColors.body,
				iconPadding = 2.dp,
				modifier = secondary(0),
				onClick = { standing = false; onImport() },
			)
			if (onReference != null) PaletteChoice(
				icon = R.drawable.ic_ref,
				label = R.string.palette_link,
				highlighted = false,
				tileSize = SecondaryFabSize,
				tint = null,
				iconPadding = 2.dp,
				modifier = secondary(1),
				onClick = { standing = false; onReference() },
			)
		}
	}
}

/** One palette choice, the circle and its label in the shared palette style. */
@Composable
private fun PaletteChoice(
	icon: Int,
	label: Int,
	highlighted: Boolean,
	modifier: Modifier = Modifier,
	tileSize: Dp = PaletteIconSize,
	tint: Color? = null,
	labelWidth: Dp = PaletteLabelWidth,
	labelFont: TextUnit = 11.sp,
	iconPadding: Dp? = null,
	onClick: (() -> Unit)? = null,
) {
	val interactionSource = remember { MutableInteractionSource() }
	val box = modifier
		.width(labelWidth)
		// a standing choice takes plain taps as well as the drag
		.then(if (onClick != null) {
			Modifier.clickable(
				interactionSource = interactionSource,
				indication = null,
				onClick = onClick,
			)
		} else Modifier)
	Column(box, horizontalAlignment = Alignment.CenterHorizontally) {
		PaletteTile(icon, tileSize, highlighted, tint, iconPadding)
		PaletteLabel(label, Modifier.padding(top = 1.dp), font = labelFont)
	}
}

@Composable
private fun PaletteTile(icon: Int, size: Dp, highlighted: Boolean, tint: Color?, pad: Dp? = null) {
	Image(
		painterResource(icon),
		contentDescription = null,
		colorFilter = tint?.let { ColorFilter.tint(it) },
		modifier = Modifier
			.size(size)
			// the hovered choice carries the header colour, and the rest
			// a light grey so the glyph stays readable
			.background(
				if (highlighted) ExplorerColors.header else ExplorerColors.paletteBackground,
				CircleShape,
			)
			.padding(pad ?: IconPadding * (size.value / PaletteIconSize.value)),
	)
}

@Composable
private fun PaletteLabel(label: Int, modifier: Modifier, font: TextUnit = 11.sp, maxLines: Int = Int.MAX_VALUE) {
	Text(
		stringResource(label),
		modifier
			.background(ExplorerColors.paletteBackground, RoundedCornerShape(3.dp))
			.padding(horizontal = 3.dp),
		fontSize = font,
		maxLines = maxLines,
		color = ExplorerColors.body,
	)
}

/** The next change of the tracked pointer, or null while another finger acts. */
private suspend fun AwaitPointerEventScope.nextChange(pointer: PointerId): PointerInputChange? =
	awaitPointerEvent().changes.firstOrNull { it.id == pointer }

/** The button: a rounded square in the title bar colour. Every size below derives from it. */
internal val FabSize = 50.dp
/** The cell of a palette icon: the size of the button, the type icon at its spot. */
private val PaletteIconSize = FabSize
private val IconPadding = 10.dp
/** The palette icons sit one button size off the edge of the button. */
internal val PaletteRadius = FabSize * 2

/** The secondary actions take two thirds of a primary diameter plus a 7dp lift. */
private val SecondaryFabBase = FabSize * 2f / 3f
private val SecondaryFabGrowth = 7.dp
/** The import caption needs the bottom edge space. */
private val ImportLabelLift = 12.dp
/** The same breathing room on the right edge as the caption takes below. */
private val SecondaryEdgeShift = 12.dp
internal val SecondaryFabSize = SecondaryFabBase + SecondaryFabGrowth

/** The label under a palette icon, wide enough for the longest kind name. */
private val PaletteLabelWidth = 72.dp
/** Room for a full second-label word beside a smaller tile. */

/** The short name under a palette icon. */
private fun paletteLabel(kind: RowKind): Int = when (kind) {
	RowKind.SUBJECT -> R.string.palette_subject
	RowKind.CHAPTER -> R.string.palette_chapter
	RowKind.WORD -> R.string.palette_word
	RowKind.NOTE -> R.string.palette_note
}

private val FabCorner = 10.dp
internal val FabMargin = 15.dp
private val FabElevation = 6.dp

/** A single gesture must climb this far before the button hides, so a lift that twitches keeps it. */
private val FabHideTravel = 15.dp

/**
 * The visibility of the New button, decided by the drag gesture.
 * - a gesture up must cover a margin before the button hides, so a finger
 *   lift that twitches the list does not drop it.
 * - a downward move shows it again and resets the travel of the gesture.
 */
@Stable
internal class FabVisibility(internal val hideAfterPx: Float) {
	var shown by mutableStateOf(true)
		private set

	fun show() {
		shown = true
	}

	fun hide() {
		shown = false
	}
}

/** The visibility holder, its hide margin in pixels of the current density. */
@Composable
internal fun rememberFabVisibility(): FabVisibility {
	val density = LocalDensity.current
	return remember { FabVisibility(with(density) { FabHideTravel.toPx() }) }
}

/**
 * Watches the vertical drags of the area for [visibility], without consuming.
 * - the initial pass sees every drag, so the button also hides where the
 *   list has nothing to scroll to.
 * - a move led sideways counts as none, so a sibling swipe that climbs a
 *   little keeps the button.
 * - a downward move shows the button and resets the travel of the gesture.
 * - [canHide] guards the drop, a list that fits the viewport keeps its
 *   button whatever the gesture.
 */
internal fun Modifier.fabDragVisibility(
	visibility: FabVisibility,
	canHide: () -> Boolean = { true },
): Modifier = pointerInput(visibility) {
	awaitEachGesture {
		val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
		// the travel of one gesture alone, a twitching lift never covers it
		var upTravel = 0f
		while (true) {
			val event = awaitPointerEvent(PointerEventPass.Initial)
			val change = event.changes.firstOrNull { it.id == down.id } ?: continue
			if (!change.pressed) break
			val delta = change.positionChange()
			// a move led sideways belongs to a sibling swipe, it is no climb
			if (abs(delta.x) > abs(delta.y)) continue
			if (delta.y > 0f) {
				upTravel = 0f
				visibility.show()
			} else if (delta.y < 0f) {
				upTravel -= delta.y
				if (upTravel >= visibility.hideAfterPx && canHide()) visibility.hide()
			}
		}
	}
}

/**
 * The arc the palette icons fan over, from straight up to straight left,
 * away from the bottom-right corner of the button.
 */
private const val PaletteStart = 90f
private const val PaletteArc = 90f
/**
 * A finger that moved less than half the button from its press point is a tap.
 * - beyond the threshold the direction picks, however short and wherever the finger sits.
 */
private val DragThreshold = FabSize / 2

/**
 * The center offset of a palette icon from the center of the button.
 * - [index] of [count] icons, fanned over the arc, see [PaletteStart].
 */
internal fun paletteOffset(index: Int, count: Int, radius: Float, mirrored: Boolean = false): Offset {
	val step = if (count > 1) PaletteArc / (count - 1) else 0f
	val angle = Math.toRadians((PaletteStart + index * step).toDouble())
	return Offset(
		(if (mirrored) -1f else 1f) * (radius * cos(angle)).toFloat(),
		(-radius * sin(angle)).toFloat(),
	)
}

/** One base-button spacing from its nearest primary, keeping that primary's label clear. */
internal fun secondaryOffset(index: Int, count: Int, mainCount: Int, radius: Float, smallDiameter: Float): Offset {
	val step = if (mainCount > 1) PaletteArc / (mainCount - 1) else PaletteArc / 2
	val baseGap = 2 * radius * sin(Math.toRadians(step / 2.0)).toFloat()
	// the extras and a primary keep the same edge gap as two primaries do
	val mainDiameter = radius / 2
	val edge = baseGap - mainDiameter
	val toPrimary = edge + mainDiameter / 2 + smallDiameter / 2
	val toEachOther = edge + smallDiameter
	val shift = toEachOther / sqrt(2f)
	val sum = shift + radius
	val x = (-sum + sqrt(sum * sum - 2 * (shift * shift + radius * radius - toPrimary * toPrimary))) / 2
	val link = Offset(x + shift, x)
	val import = Offset(x, x + shift)
	return if (index == 0) import else link
}

/** The hovered palette icon for a drag of dx, dy from the press point.
 * - the icon whose sector the direction falls into.
 * - the corner icons are the easy reaches, so every middle one claims two thirds of the gap.
 * - the space behind the arc splits at its midpoint between the two ends.
 * - returns -1 while the drag stays under [threshold], since that is a tap.
 */
internal fun paletteHover(dx: Float, dy: Float, count: Int, threshold: Float, mirrored: Boolean = false): Int {
	if (hypot(dx, dy) < threshold) return -1
	if (count == 1) return 0
	// y grows down in Compose, so negate it for the math angle, where up is 90°.
	// the wrap keeps the left direction at 180° instead of -180° from atan2
	val x = if (mirrored) -dx else dx
	val angle = ((Math.toDegrees(atan2(-dy, x).toDouble()) + 360.0) % 360.0).toFloat()
	val step = PaletteArc / (count - 1)
	// the sector boundary at the start of the gap plus [share] of it.
	// the corner icons weigh one, and the middle ones two
	fun boundary(i: Int): Float {
		if (i == count)
			// the wrap behind the arc, at the circular midpoint of the ends
			return PaletteStart + step * (count - 1) + (360f - PaletteArc) / 2
		fun weight(i: Int) = if (i == 0 || i == count - 1) 1f else 2f
		val share = weight(i - 1) / (weight(i - 1) + weight(i))
		return PaletteStart + step * (i - 1) + step * share
	}
	// icon 0 owns from behind the arc around to its boundary with icon 1
	if (angle < boundary(1) || angle >= boundary(count)) return 0
	for (i in 1 until count) if (angle < boundary(i + 1)) return i
	return count - 1
}
