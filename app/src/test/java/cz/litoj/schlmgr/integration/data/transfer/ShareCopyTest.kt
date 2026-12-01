package cz.litoj.schlmgr.integration.data.transfer

import android.net.Uri
import cz.litoj.schlmgr.app.GlobalDependencies
import cz.litoj.schlmgr.data.transfer.FileGateway
import java.io.File
import java.util.concurrent.atomic.AtomicReference
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * - the shared copy is the only folder another app ever sees.
 * - each share keeps its own file, so a later share cannot replace it.
 * - the tests watch the file behind a false door, see [ShareProviderTest].
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ShareCopyTest {

	private val ctx get() = RuntimeEnvironment.getApplication()
	private val shared get() = File(ctx.cacheDir, "shared")

	/** The real door caches one folder per JVM, so the suite keeps it for one test only. */
	private val realDoor = FileGateway.shareUri

	@Before
	fun setUp() {
		GlobalDependencies.appContext = ctx
		FileGateway.shareUri = { _, file -> Uri.fromFile(file) }
	}

	@After
	fun tearDown() {
		FileGateway.shareUri = realDoor
	}

	private fun copiedText(uri: Uri) = File(uri.path!!).readText()

	@Test
	fun `the door receives the copy inside the shared folder`() {
		val uri = FileGateway.shareCopy(ctx, "Kapitel.txt", "w1;t1\n")

		assertEquals(shared, File(uri.path!!).parentFile)
		assertTrue(uri.lastPathSegment!!.startsWith("Kapitel"))
	}

	@Test
	fun `the copy carries the exported text`() {
		val uri = FileGateway.shareCopy(ctx, "Kapitel.txt", "w1;t1\n")

		assertEquals("w1;t1\n", copiedText(uri))
	}

	@Test
	fun `concurrent same-named shares keep their own content`() {
		val first = AtomicReference<Uri>()
		val second = AtomicReference<Uri>()
		val left = Thread { first.set(FileGateway.shareCopy(ctx, "Same.txt", "first\n")) }
		val right = Thread { second.set(FileGateway.shareCopy(ctx, "Same.txt", "second\n")) }
		left.start()
		right.start()
		left.join()
		right.join()

		assertNotEquals(first.get(), second.get())
		assertEquals("first\n", copiedText(first.get()))
		assertEquals("second\n", copiedText(second.get()))
	}

	@Test
	fun `a name of path characters lands as one file of its own`() {
		val uri = FileGateway.shareCopy(ctx, "a/b\\c:d.txt", "text\n")

		assertEquals("text\n", copiedText(uri))
		assertTrue("the name keeps no path character", '_' in File(uri.path!!).name)
	}

	@Test
	fun `an endless name is cut to a file name`() {
		val uri = FileGateway.shareCopy(ctx, "n".repeat(400) + ".txt", "text\n")

		assertTrue("the name stays short", File(uri.path!!).name.length < 100)
	}
}
