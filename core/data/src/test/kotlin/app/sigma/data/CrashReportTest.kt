package app.sigma.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/**
 * The crash report is the one place where a browser writes down what went wrong.
 * These tests pin the privacy guarantees, because a later refactor could quietly
 * turn a stack trace into a list of the sites the user visited.
 */
class CrashReportTest {

    @Test
    fun `urls are removed from messages`() {
        val raw = "Failed to load https://bank.example/account?token=abc for user"

        val clean = CrashReport.sanitize(raw)

        assertFalse(clean.contains("bank.example"))
        assertFalse(clean.contains("token=abc"))
        assertTrue(clean.contains("[link]"))
        assertTrue(clean.contains("for user"))
    }

    @Test
    fun `email addresses and long tokens are removed`() {
        val clean = CrashReport.sanitize(
            "session a@b.co with key 0123456789abcdef0123456789abcdef01234567",
        )

        assertFalse(clean.contains("a@b.co"))
        assertFalse(clean.contains("0123456789"))
        assertTrue(clean.contains("[email]"))
        assertTrue(clean.contains("[token]"))
    }

    @Test
    fun `sanitize never returns more than the cap`() {
        val clean = CrashReport.sanitize("كلمة ".repeat(CrashReport.MAX_REPORT_CHARS))
        assertTrue(clean.length <= CrashReport.MAX_REPORT_CHARS)
    }

    @Test
    fun `format keeps the type and a bounded number of frames`() {
        val error = IllegalStateException("boom")
        val report = CrashReport.format(error, atMillis = 1_700_000_000_000L)

        assertTrue(report.contains("java.lang.IllegalStateException"))
        assertTrue(report.contains("message: boom"))
        assertTrue(report.contains("1700000000000"))
        val frames = report.lines().count { it.startsWith("at ") }
        assertTrue(frames in 1..CrashReport.MAX_FRAMES)
    }

    @Test
    fun `format redacts the message it carries`() {
        val report = CrashReport.format(
            IOException("timeout at https://private.example/x"),
            atMillis = 1,
        )

        assertFalse(report.contains("private.example"))
        assertTrue(report.contains("[link]"))
    }

    @Test
    fun `format survives a null message and an empty cause`() {
        val report = CrashReport.format(RuntimeException(), atMillis = 5)

        assertTrue(report.contains("message: -"))
        assertEquals("RuntimeException", CrashReport.summary(report))
    }

    @Test
    fun `summary falls back for unrecognised input`() {
        assertEquals("unknown", CrashReport.summary("nothing useful here"))
        assertEquals("IOException", CrashReport.summary("type: java.io.IOException\nmessage: x"))
    }
}
