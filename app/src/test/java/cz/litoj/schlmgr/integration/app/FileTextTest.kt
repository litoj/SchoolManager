package cz.litoj.schlmgr.integration.app

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import cz.litoj.schlmgr.app.FileText
import cz.litoj.schlmgr.app.Startup
import cz.litoj.schlmgr.data.Progress
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * - reads strip a UTF-8 byte order mark, so the first parsed name stays clean.
 * - reads count their bytes for the progress bar.
 * - writes round-trip multi-byte text.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FileTextTest {

	private val context: Context get() = RuntimeEnvironment.getApplication()

	@Test
	fun `readText strips a UTF-8 byte order mark`() {
		val file = File(context.cacheDir, "bom.txt")
		file.writeText("\uFEFFchapter {\nword;trl\n}")

		val content = FileText.readText(context, DocumentFile.fromFile(file).uri)

		// a BOM left in would prefix the first parsed name invisibly
		assertEquals("chapter {\nword;trl\n}", content)
	}

	@Test
	fun `readText reports the bytes it reads`() {
		val file = File(context.cacheDir, "list.txt")
		val text = "chapter {\nword;trl\n}"
		file.writeText(text)
		var reported = 0

		val content = FileText.readText(
			context, DocumentFile.fromFile(file).uri, Progress { reported += it })

		assertEquals(text, content)
		assertEquals(file.length(), reported.toLong())
	}

	@Test
	fun `writeText round-trips multi-byte text`() {
		val target = File(context.cacheDir, "out.txt")
		val text = buildString { repeat(4_000) { append("číše řecká;") } }

		assertTrue(FileText.writeText(context, DocumentFile.fromFile(target).uri, text))
		assertEquals(text, FileText.readText(context, DocumentFile.fromFile(target).uri))
	}

	@Test
	fun `a revoked read reports a failed document`() {
		Startup.init(context)
		val source = Uri.parse("content://schlmgr.test/revoked-read.txt")
		shadowOf(context.contentResolver).registerInputStream(source,
			object : ByteArrayInputStream(ByteArray(0)) {
				override fun read(b: ByteArray, off: Int, len: Int): Int =
					throw SecurityException("revoked")
			})

		assertNull(FileText.readText(context, source))
	}

	@Test
	fun `a revoked write reports a failed document`() {
		Startup.init(context)
		val target = Uri.parse("content://schlmgr.test/revoked-write.txt")
		shadowOf(context.contentResolver).registerOutputStream(target,
			object : ByteArrayOutputStream() {
				override fun write(b: ByteArray, off: Int, len: Int) =
					throw SecurityException("revoked")
			})

		assertFalse(FileText.writeText(context, target, "fix"))
	}
}
