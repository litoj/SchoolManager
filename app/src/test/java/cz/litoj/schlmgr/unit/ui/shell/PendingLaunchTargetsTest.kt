package cz.litoj.schlmgr.unit.ui.shell

import cz.litoj.schlmgr.app.UserMessages.UiMessage
import cz.litoj.schlmgr.ui.shell.MainLaunchTarget
import cz.litoj.schlmgr.ui.shell.PendingLaunchTargets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PendingLaunchTargetsTest {

	@Test
	fun `overlapping launches publish in arrival order`() {
		var queue = PendingLaunchTargets()
		val first = MainLaunchTarget(listOf(1), true, UiMessage.Text("one", "one"), 1)
		val second = MainLaunchTarget(listOf(2), false, UiMessage.Text("two", "two"), 2)

		val initial = queue
		queue = queue.add(first)
		queue = queue.add(second)

		assertNotSame(initial, queue)
		assertEquals(first, queue.next())
		queue = queue.consume(first)
		assertEquals(second, queue.next())
		queue = queue.consume(second)
		assertTrue(queue.isEmpty())
		assertNull(queue.next())
	}
}
