package cz.litoj.schlmgr.unit.ui.component

import androidx.compose.ui.geometry.Offset
import cz.litoj.schlmgr.ui.component.DoubleTapDetector
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The classification of the second tap of a double by time and place.
 */
class DoubleTapDetectorTest {

	private val detector = DoubleTapDetector(spanPx = 32f, windowMs = 300L)

	private fun tap(
		source: DoubleTapDetector = detector, position: Offset, at: Long, isWord: Boolean = true,
	): Boolean {
		source.onDown(position, at, isWord)
		return source.onUp(position, at)
	}

	@Test
	fun `two word taps in the window at one place form a double`() {
		assertFalse(tap(position = Offset(100f, 100f), at = 1_000L))
		assertTrue(tap(position = Offset(110f, 105f), at = 1_200L))
	}

	@Test
	fun `a second tap outside the place stays single`() {
		tap(position = Offset(100f, 100f), at = 1_000L)
		assertFalse(tap(position = Offset(200f, 100f), at = 1_200L))
	}

	@Test
	fun `a second tap outside the window stays single`() {
		tap(position = Offset(100f, 100f), at = 1_000L)
		assertFalse(tap(position = Offset(105f, 100f), at = 1_400L))
	}

	@Test
	fun `a previous tap on another row kind stays single`() {
		tap(position = Offset(100f, 100f), at = 1_000L, isWord = false)
		assertFalse(tap(position = Offset(100f, 100f), at = 1_200L))
	}

	@Test
	fun `a reset breaks the pair across a content change`() {
		detector.onDown(Offset(100f, 100f), at = 1_000L, isWord = true)

		// the list swapped its content, so a tap in the new list cannot close a double
		detector.reset()
		assertFalse(tap(position = Offset(105f, 100f), at = 1_100L))
	}

	@Test
	fun `the first tap of a list is single`() {
		assertFalse(tap(position = Offset(100f, 100f), at = 1_000L))
	}

	@Test
	fun `a swipe leaves no completed tap for the next down`() {
		detector.onDown(Offset(100f, 100f), at = 1_000L, isWord = true)
		detector.onMove(Offset(150f, 100f))
		detector.onUp(Offset(150f, 100f), at = 1_050L)

		assertFalse(tap(position = Offset(105f, 100f), at = 1_100L))
	}

	@Test
	fun `a hold leaves no first tap for the next down`() {
		detector.onDown(Offset(100f, 100f), at = 1_000L, isWord = true)
		detector.onUp(Offset(100f, 100f), at = 1_400L)

		assertFalse(tap(position = Offset(105f, 100f), at = 1_500L))
	}

	@Test
	fun `a zero window never closes a double`() {
		val off = DoubleTapDetector(spanPx = 32f, windowMs = 0L)
		tap(off, Offset(100f, 100f), 1_000L)
		assertFalse(tap(off, Offset(100f, 100f), 1_001L))
	}
}
