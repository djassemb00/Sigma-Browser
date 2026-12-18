package app.sigma.browser

import android.content.Context
import app.sigma.data.CrashReport
import java.io.File

/**
 * Keeps the last crash on disk so the next launch can explain itself.
 *
 * Deliberately local-only: no crash SDK, no network call, no identifier. The
 * report is redacted by [CrashReport] before it is written, and it is deleted as
 * soon as the user is shown the recovery notice — whether they copy it or
 * dismiss it.
 */
object CrashGuard {

    private const val FILE_NAME = "last_crash.txt"
    private const val MAX_BYTES = 16 * 1024

    /** Chains onto the platform handler instead of replacing it. */
    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()

        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            // Writing must never mask the original crash.
            runCatching { store(app, error) }
            if (previous != null) {
                previous.uncaughtException(thread, error)
            } else {
                android.os.Process.killProcess(android.os.Process.myPid())
                kotlin.system.exitProcess(1)
            }
        }
    }

    /** Returns the stored report once, then forgets it. */
    fun consume(context: Context): String? {
        val file = file(context)
        if (!file.exists()) return null

        val text = runCatching { file.readText() }.getOrNull()
        runCatching { file.delete() }
        return text
            ?.takeIf { it.isNotBlank() }
            ?.take(MAX_BYTES)
    }

    private fun store(context: Context, error: Throwable) {
        val report = CrashReport.format(error, System.currentTimeMillis())
        runCatching { file(context).writeText(report.take(MAX_BYTES)) }
    }

    private fun file(context: Context): File =
        File(context.applicationContext.filesDir, FILE_NAME)
}
