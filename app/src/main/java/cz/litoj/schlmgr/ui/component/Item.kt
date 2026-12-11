package cz.litoj.schlmgr.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cz.litoj.schlmgr.R
import cz.litoj.schlmgr.data.db.DbItem
import cz.litoj.schlmgr.ui.viewmodel.ExplorerRowVariant
import cz.litoj.schlmgr.ui.viewmodel.ItemRow
import cz.litoj.schlmgr.ui.viewmodel.RowKind
import cz.litoj.schlmgr.ui.viewmodel.RowView
import cz.litoj.schlmgr.ui.viewmodel.StaticRow
import cz.litoj.schlmgr.ui.viewmodel.TranslationLine
import kotlin.math.min

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Item(
	item: RowView,
	onClick: () -> Unit,
	onLongClick: () -> Unit,
	modifier: Modifier = Modifier,
	/** The position number tapped, which marks the row or toggles its pick. */
	onPositionClick: (() -> Unit)? = null,
	/** The position number arms an immediate reorder or a deferred selection paint. */
	onPositionDragStart: (() -> Unit)? = null,
	positionDragConsumesDown: Boolean = true,
	descVisible: Boolean,
	variant: ExplorerRowVariant = ExplorerRowVariant.Browse,
	positionWidth: Dp,
	infoAction: (@Composable () -> Unit)? = null,
	answer: (@Composable () -> Unit)? = null,
	trailing: (@Composable () -> Unit)? = null,
	referenceAction: (@Composable () -> Unit)? = null,
	onInnerInfo: ((TranslationLine) -> Unit)? = null,
	/** A new step flashes the row once, the landing effect of a jump. */
	pulseStep: Int? = null,
	/** The settings preview paints the react spot, the live rows keep it transparent. */
	reactSpotVisible: Boolean = false,
) {
	val pulseAlpha = remember { Animatable(0f) }
	LaunchedEffect(pulseStep) {
		if (pulseStep == null) return@LaunchedEffect
		pulseAlpha.snapTo(1f)
		pulseAlpha.animateTo(0f, tween(PulseDurationMs))
	}
	val pulse = ExplorerColors.pulseRow
	val background = if (item.selected || item.batched) ExplorerColors.selectedRow
	else pulse.copy(alpha = pulse.alpha * pulseAlpha.value)
	val viewConfiguration = LocalViewConfiguration.current
	// the spot keeps its exact bounds, so the minimum touch size never grows past it
	val exactTouch = remember(viewConfiguration) { ExactTouchViewConfiguration(viewConfiguration) }
	val actionable = onPositionClick != null || onPositionDragStart != null
	Box(modifier) {
		Row(
			Modifier
				.fillMaxWidth()
				// the selection rides the background of the row, which paints under the
				// success-ratio tint of the position cell, so the whole row highlights
				.background(background)
				.successRatioBand(item, tintBandWidth(positionWidth))
				// no ripple: the press feedback is the selection tint and the drag itself
				.combinedClickable(
					interactionSource = remember { MutableInteractionSource() },
					indication = null,
					onClick = onClick,
					onLongClick = onLongClick,
				),
		) {
			PositionCell(item, variant, positionWidth, Modifier.align(Alignment.CenterVertically))
			// the wrapper column holds the texts and the trailing actions.
			// so the separator below them spans the part of the row without the success-rate colour.
			Column(Modifier.weight(1f)) {
				Row(Modifier.fillMaxWidth()) {
					Column(
						Modifier
							.weight(1f)
							.padding(start = ItemNameStartPadding, top = ItemNameTopPadding),
					) {
						if (item.translations.isNotEmpty()) {
							// a flipped row lists the inner items under the unified score of the row.
							// each line carries its own description, inline or as the icon.
							item.translations.forEach { line ->
								Row(Modifier.fillMaxWidth()) {
									Column(Modifier.weight(1f)) {
										Text(
											line.name,
											fontSize = ItemNameFont,
											color = ExplorerColors.body,
											modifier = Modifier.padding(vertical = ItemNameVerticalPadding),
										)
										if (descVisible && ItemRow.showsDescription(line.description)) {
											Text(line.description, fontSize = 15.sp, color = ExplorerColors.description)
										}
									}
									if (line.description.isNotEmpty() && !ItemRow.showsDescription(line.description) && onInnerInfo != null) {
										ActionSlot { InfoActionIcon(line.name) { onInnerInfo(line) } }
									}
								}
							}
						} else {
							Text(
								item.name,
								fontSize = ItemNameFont,
								color = ExplorerColors.body,
								modifier = Modifier.padding(vertical = ItemNameVerticalPadding),
							)
							if (descVisible && ItemRow.showsDescription(item.description)) {
								Text(item.description, fontSize = 15.sp, color = ExplorerColors.description)
							}
						}
						if (ItemRow.searchShowPath) {
							val track = item.trackPath
							if (!track.isNullOrEmpty()) ItemTrackPath(track)
						}
						if (answer != null) answer()
					}
					if (infoAction != null) ActionSlot { infoAction() }
					if (trailing != null) Box(Modifier.align(Alignment.CenterVertically)) { trailing() }
					if (referenceAction != null) ActionSlot { referenceAction() }
				}
				HairlineDivider()
			}
		}

		// the spot sits over the band, so its height follows the row set by the text column
		if (actionable || reactSpotVisible) {
			CompositionLocalProvider(LocalViewConfiguration provides exactTouch) {
				Box(Modifier.matchParentSize(), contentAlignment = Alignment.CenterStart) {
					Box(
						Modifier
							.fillMaxHeight()
							.width(reactSpotWidth(positionWidth, RowReactMargin.percent))
							.then(
								if (reactSpotVisible) Modifier.reactSpotPreview(
									ExplorerColors.body.copy(alpha = 0.28f),
									ExplorerColors.body.copy(alpha = 0.90f),
								) else Modifier
							)
							.testTag(RowPositionTag)
							.semantics {
								// the name tells the accessibility service which row the number acts on
								if (actionable) contentDescription = item.name
							}
							.then(
								if (onPositionClick != null) Modifier.combinedClickable(
									interactionSource = remember { MutableInteractionSource() },
									indication = null,
									onClick = onPositionClick,
									onLongClick = onLongClick,
								) else Modifier
							)
							.then(
								if (onPositionDragStart != null) Modifier.positionDrag(
									onPositionDragStart,
									positionDragConsumesDown,
								) else Modifier
							),
					)
				}
			}
		}

		// an untested row keeps no tint, so its bottom line joins across the band
		if (item.ratio < 0) Box(
			Modifier
				.align(if (LocalLayoutDirection.current == LayoutDirection.Ltr)
					Alignment.BottomStart else Alignment.BottomEnd)
				.width(tintBandWidth(positionWidth)),
		) { HairlineDivider() }
	}
}

@Composable
private fun ItemTrackPath(path: List<DbItem>) {
	val color = ExplorerColors.body.copy(alpha = 0.38f)
	Row(
		Modifier.padding(top = 4.dp, bottom = 2.dp),
		verticalAlignment = Alignment.CenterVertically,
	) {
		Image(
			painterResource(R.drawable.ic_chapter),
			contentDescription = null,
			modifier = Modifier
				.padding(end = 3.dp)
				.size(10.dp),
			colorFilter = ColorFilter.tint(color),
		)
		path.forEachIndexed { index, item ->
			Text(
				item.name,
				fontSize = 10.sp,
				color = color,
				maxLines = 1,
			)
			if (index < path.size - 1) {
				Image(
					painterResource(R.drawable.ic_bread_crumbs),
					contentDescription = null,
					modifier = Modifier
						.padding(horizontal = 2.5.dp)
						.size(width = 3.5.dp, height = 6.dp),
					colorFilter = ColorFilter.tint(color),
				)
			}
		}
	}
}

@Composable
private fun PositionCell(
	item: RowView,
	variant: ExplorerRowVariant,
	width: Dp,
	modifier: Modifier = Modifier,
) {
	Row(modifier, verticalAlignment = Alignment.CenterVertically) {
		Text(
			positionText(item.position),
			fontSize = CellMetrics.of(variant).textSize,
			color = ExplorerColors.positionText,
			maxLines = 1,
			softWrap = false,
			modifier = Modifier
				.padding(horizontal = CellSidePadding)
				.width(width),
		)
		// the type icon keeps the row's default tap and long press
		Image(
			painterResource(item.kind.iconRes),
			contentDescription = null,
			modifier = Modifier
				.size(IconSize)
				.testTag(RowIconTag),
		)
	}
}

/**
 * The number's own tap width plus its reaction margin over the type icon.
 * - zero percent stops at the number, a hundred percent reaches the band's end.
 */
internal fun reactSpotWidth(positionWidth: Dp, percent: Int): Dp {
	val number = positionWidth + CellSidePadding * 2
	return number + IconSize * (percent.coerceIn(0, 100) / 100f)
}

/**
 * The settings preview washes the spot and outlines it, so it reads over the ratio tint.
 */
private fun Modifier.reactSpotPreview(fill: Color, outline: Color): Modifier =
	this
		.drawBehind { drawRect(fill) }
		.border(1.5.dp, outline)

/**
 * The position-number drag arm: the press marks the row and blocks the row tap under it.
 * - the move then claims the drag, so the box renders like a long-press drag.
 */
@Composable
private fun Modifier.positionDrag(onDragStart: () -> Unit, consumesDown: Boolean): Modifier {
	val currentDragStart by rememberUpdatedState(onDragStart)
	return pointerInput(Unit, consumesDown) {
		awaitEachGesture {
			val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
			// only immediate reorder consumes at once, a deferred tap decides on release
			if (consumesDown) down.consume()
			currentDragStart()
		}
	}
}

/** A view configuration that keeps a small tap target at its exact bounds. */
private class ExactTouchViewConfiguration(base: ViewConfiguration) : ViewConfiguration by base {
	override val minimumTouchTargetSize = DpSize.Zero
}

internal fun positionText(position: Int): String = "$position."

/**
 * The one width every position cell of a list takes: the widest displayed
 * position at the number size of the variant, measured once.
 * - rows only consume the result, so all numbers line up.
 */
@Composable
internal fun positionColumnWidth(
	maxPosition: Int,
	variant: ExplorerRowVariant,
): Dp {
	val measurer = rememberTextMeasurer()
	val density = LocalDensity.current
	val size = CellMetrics.of(variant).textSize
	val style = TextStyle(fontSize = size)
	// navigation keeps the digit widths until the text metrics change.
	val widths = remember(measurer, size, density, density.fontScale) {
		IntArray(10) { measurer.measure(it.toString(), style).size.width }
	}
	return remember(maxPosition, widths) {
		with(density) {
			measurer.measure(positionText(widestPosition(maxPosition) { widths[it] }), style)
				.size.width.toDp()
		}
	}
}

@Composable
private fun ActionSlot(content: @Composable () -> Unit) {
	Box(Modifier.size(ActionIconSize), contentAlignment = Alignment.Center) { content() }
}

/**
 * Success-ratio tint with a low alpha so it stays readable over both themes.
 * - a red-to-yellow ramp below 50 % and a yellow-to-green ramp above it.
 * - the peak alpha comes from [SuccessBand], the green end keeps half of it.
 * - below 50 % a row with three or more tests adds a step per failure, capped at full alpha.
 * - a chapter or subject adds 1 % of the peak per failure, since its count spans many words.
 * - an untested row and an empty container stay untinted.
 */
internal fun successRatioArgb(
	ratio: Int,
	testedCount: Int = 0,
	failedTests: Int = 0,
	peak: Int = SuccessBand.peakAlpha(),
	failureStepDivisor: Int = FAILURE_STEP_DIVISOR,
): Int {
	if (ratio < 0) return 0
	// the red side deepens with every failure once enough tests back the rate
	val alpha = if (ratio < 50)
		if (testedCount >= FAILURE_STEP_MIN_TESTS)
			(peak + failedTests * peak / failureStepDivisor).coerceAtMost(0xFF)
		else peak
	else {
		// the green end keeps half the peak, whose higher luminance keeps the band light
		val green = peak / 2
		green + (100 - ratio) * (peak - green) / 50
	}
	// below 50 the green channel ramps up with the ratio, so the tint turns yellow
	// above 50 the red channel fades with the ratio, so the tint runs to green
	return if (ratio < 50)
		(alpha shl 24) or 0xFF0000 or ((ratio * 256 / 50).coerceIn(0, 255) shl 8) or 0x22
	else
		(alpha shl 24) or (((100 - ratio) * 256 / 50).coerceIn(0, 255) shl 16) or 0xFF00 or 0x22
}

internal fun successRatioBackground(item: RowView): Color =
	Color(successRatioArgb(
		item.ratio, item.testedCount, item.failedTests,
		failureStepDivisor = when (item.kind) {
			RowKind.CHAPTER, RowKind.SUBJECT -> CONTAINER_FAILURE_STEP_DIVISOR
			else -> FAILURE_STEP_DIVISOR
		},
	))

private val CellSidePadding = 2.dp

internal val ItemNameFont = 20.sp
private val ItemNameStartPadding = 3.dp
private val ItemNameTopPadding = 3.dp
private val ItemNameVerticalPadding = 2.dp

private fun tintBandWidth(positionWidth: Dp) = positionWidth + CellSidePadding * 2 + IconSize

/**
 * The success-ratio band behind the position cell, painted in the draw phase.
 * - it spans the full row height, which the text column sets.
 * - measuring that height in layout would cost the intrinsic pass, about 13 % of the scroll floor.
 * - so the band is only drawn, with the cell content centered.
 * - [tintBandWidth] gives the width of the band.
 */
private fun Modifier.successRatioBand(item: RowView, bandWidth: Dp): Modifier = drawBehind {
	val band = bandWidth.toPx()
	val x = if (layoutDirection == LayoutDirection.Ltr) 0f else size.width - band
	drawRect(
		successRatioBackground(item),
		topLeft = Offset(x, 0f),
		size = Size(band, size.height),
	)
}

private class CellMetrics private constructor(val textSize: androidx.compose.ui.unit.TextUnit) {
	companion object {
		val Browse = CellMetrics(18.sp)

		val Search = CellMetrics(15.sp)

		fun of(variant: ExplorerRowVariant) =
			if (variant == ExplorerRowVariant.Browse) Browse else Search
	}
}

private val ActionIconSize = 30.dp

/** The type icon of every row, which a test finds by its row index. */
internal const val RowIconTag = "row_icon"

/** The position number of every row, which owns the select and drag gesture. */
internal const val RowPositionTag = "row_position"

private const val PulseDurationMs = 650

/** The band deepens only once a rate rests on this many tests. */
private const val FAILURE_STEP_MIN_TESTS = 3

/** One failure adds a tenth of the peak to a word's red side. */
private const val FAILURE_STEP_DIVISOR = 10

/** A chapter or subject spans many words, so one failure adds a hundredth of the peak. */
private const val CONTAINER_FAILURE_STEP_DIVISOR = 100

val RowKind.iconRes: Int
	get() = when (this) {
		RowKind.SUBJECT -> R.drawable.ic_subject
		RowKind.NOTE -> R.drawable.ic_note
		RowKind.CHAPTER -> R.drawable.ic_chapter
		RowKind.WORD -> R.drawable.ic_word
	}

@Preview(showBackground = true, backgroundColor = 0xFFFFFF, name = "Row variants")
@Composable
private fun ItemPreviews() {
	// the widths the real list would compute for these positions, per variant.
	val browseWidth = positionColumnWidth(8, ExplorerRowVariant.Browse)
	val searchWidth = positionColumnWidth(8, ExplorerRowVariant.Search)
	Column {
		Item(PreviewModels.subject(3, 64, "Mathematics"), {}, {}, descVisible = false, positionWidth = browseWidth)
		Item(PreviewModels.chapter(1, -1, "Integrals"), {}, {}, descVisible = false, positionWidth = browseWidth)
		Item(PreviewModels.chapter(2, 23, "Derivatives"), {}, {}, descVisible = false, positionWidth = browseWidth)
		Item(
			PreviewModels.word(4, 100, "das Haus"),
			{}, {}, descVisible = false,
			positionWidth = browseWidth,
			infoAction = { Image(painterResource(R.drawable.ic_desc_popup), null, Modifier.size(IconSize)) },
		)
		Item(
			PreviewModels.word(5, 0, "die Schule\n школа").copy(selected = true),
			{}, {},
			descVisible = true,
			positionWidth = browseWidth,
		)
		Item(
			PreviewModels.chapter(6, -1, "Old results"),
			{}, {}, descVisible = false,
			variant = ExplorerRowVariant.Search,
			positionWidth = searchWidth,
		)
		Item(PreviewModels.reference(8, "see: Algebra"), {}, {}, descVisible = false, positionWidth = browseWidth)
	}
}

private object PreviewModels {
	private var id = 0

	// previews render a sample row, since no controller stands behind them

	fun subject(pos: Int, ratio: Int, name: String) =
		row(pos, ratio, name, RowKind.SUBJECT)

	fun chapter(pos: Int, ratio: Int, name: String) =
		row(pos, ratio, name, RowKind.CHAPTER)

	fun word(pos: Int, ratio: Int, name: String) =
		row(pos, ratio, name, RowKind.WORD).copy(description = "podstatné jméno")

	fun reference(pos: Int, name: String) =
		row(pos, -1, name, RowKind.WORD).copy(isReference = true)

	private fun row(pos: Int, ratio: Int, name: String, kind: RowKind) = StaticRow(
		key = "preview-${id++}", position = pos, name = name, description = "",
		kind = kind, ratio = ratio, isReference = false, selected = false,
	)
}
