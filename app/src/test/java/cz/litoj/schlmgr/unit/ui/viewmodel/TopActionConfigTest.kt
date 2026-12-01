package cz.litoj.schlmgr.unit.ui.viewmodel

import cz.litoj.schlmgr.app.Settings
import cz.litoj.schlmgr.ui.viewmodel.ExplorerAction.FILTER
import cz.litoj.schlmgr.ui.viewmodel.ExplorerAction.SELECT_ALL
import cz.litoj.schlmgr.ui.viewmodel.ExplorerAction.SORT
import cz.litoj.schlmgr.ui.viewmodel.TopActionConfig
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
class TopActionConfigTest {

	private lateinit var settings: Settings

	@Before
	fun setUp() {
		settings = Settings(RuntimeEnvironment.getApplication())
		settings.remove(ORDER_KEY)
	}

	@After
	fun tearDown() {
		settings.remove(ORDER_KEY)
	}

	@Test
	fun `a moved top action keeps its new order in storage`() {
		val moved = TopActionConfig(TopActionConfig.DEFAULT_ORDER).moved(from = 2, to = 0)

		assertEquals(listOf(FILTER, SELECT_ALL, SORT), moved.order)
		TopActionConfig.save(settings, moved.order)
		assertEquals(moved.order, TopActionConfig.load(settings).order)
	}

	@Test
	fun `a damaged top-action record falls back to the default`() {
		settings.set(ORDER_KEY, "FILTER,UNKNOWN")

		assertEquals(TopActionConfig.DEFAULT_ORDER, TopActionConfig.load(settings).order)
	}

	private companion object {
		const val ORDER_KEY = "top_actions"
	}
}
