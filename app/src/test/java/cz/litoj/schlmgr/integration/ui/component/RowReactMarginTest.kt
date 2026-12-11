package cz.litoj.schlmgr.integration.ui.component

import cz.litoj.schlmgr.app.Settings
import cz.litoj.schlmgr.ui.component.RowReactMargin
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RowReactMarginTest {
	private lateinit var settings: Settings

	@Before
	fun setUp() {
		settings = Settings(RuntimeEnvironment.getApplication())
		RowReactMargin.setMargin(settings, 0)
	}

	@After
	fun tearDown() {
		RowReactMargin.setMargin(settings, 0)
	}

	@Test
	fun `the margin clamps to the hundred`() {
		RowReactMargin.setMargin(settings, 150)
		assertEquals(100, RowReactMargin.percent)
	}

	@Test
	fun `the stored margin comes back`() {
		RowReactMargin.setMargin(settings, 40)
		RowReactMargin.applyStoredOptions(settings)
		assertEquals(40, RowReactMargin.percent)
	}
}
