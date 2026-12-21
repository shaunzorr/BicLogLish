package com.bicloglish.app.crash

import android.content.Context
import android.os.Build
import com.bicloglish.app.BuildConfig
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Keeps the stack trace of the last crash (and of errors caught in background work) in app storage,
 * so it can be shown and shared on the next launch. Nothing leaves the phone unless the user shares it.
 */
class CrashLog(context: Context) {
    private val file = File(context.filesDir, "crash_report.txt")

    /** Records uncaught exceptions on any thread, then lets the system handle the crash as usual. */
    fun install() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { write("CRASH on thread \"${thread.name}\"", error) }
            previous?.uncaughtException(thread, error)
        }
    }

    /** Records an error that was caught and didn't crash the app. */
    fun recordCaught(where: String, error: Throwable) {
        runCatching { write("Caught error in $where (the app kept running)", error) }
    }

    /** The saved report, if there's one the user hasn't dismissed. */
    fun pending(): String? = runCatching { file.takeIf { it.exists() }?.readText()?.takeIf { it.isNotBlank() } }.getOrNull()

    fun clear() {
        runCatching { file.delete() }
    }

    @Synchronized
    private fun write(title: String, error: Throwable) {
        val trace = StringWriter().also { error.printStackTrace(PrintWriter(it)) }.toString()
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        val entry = buildString {
            appendLine("== $title ==")
            appendLine("Time: $time")
            appendLine("App: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine(trace.take(MAX_TRACE))
        }
        // Newest first; keep the file small.
        val existing = if (file.exists()) file.readText() else ""
        file.writeText((entry + "\n" + existing).take(MAX_FILE))
    }

    private companion object {
        const val MAX_TRACE = 12_000
        const val MAX_FILE = 40_000
    }
}
