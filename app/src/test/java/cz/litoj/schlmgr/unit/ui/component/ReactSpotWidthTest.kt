package cz.litoj.schlmgr.unit.ui.component

import androidx.compose.ui.unit.dp
import cz.litoj.schlmgr.ui.component.reactSpotWidth
import org.junit.Assert.assertEquals
import org.junit.Test

class ReactSpotWidthTest {

	@Test
	fun `zero percent stops at the number`() {
		assertEquals(24.dp, reactSpotWidth(20.dp, 0))
	}

	@Test
	fun `half the margin covers half the icon`() {
		assertEquals(36.dp, reactSpotWidth(20.dp, 50))
	}

	@Test
	fun `a hundred percent reaches the end of the band`() {
		assertEquals(48.dp, reactSpotWidth(20.dp, 100))
	}

	@Test
	fun `the percent clamps to its range`() {
		assertEquals(24.dp, reactSpotWidth(20.dp, -10))
		assertEquals(48.dp, reactSpotWidth(20.dp, 150))
	}
}
