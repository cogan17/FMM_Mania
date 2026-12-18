package com.cogan.fmmmania.ui

import android.content.Context
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** App log kept in memory and in a file, shown on the Log tab and shareable for bug reports. */
object AppLog {
    private const val MAX_BYTES = 256 * 1024
    private var file: File? = null
    private val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)

    fun init(context: Context) {
        val f = File(context.filesDir, "fmm_mania.log")
        if (f.exists() && f.length() > MAX_BYTES) {
            val tail = f.readText().takeLast(MAX_BYTES / 2)
            f.writeText(tail)
        }
        file = f
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            error("CRASH in thread ${t.name}", e)
            previous?.uncaughtException(t, e)
        }
    }

    @Synchronized
    fun info(msg: String) = write("INFO", msg)

    @Synchronized
    fun error(msg: String, e: Throwable? = null) {
        val trace = e?.let {
            val sw = StringWriter()
            it.printStackTrace(PrintWriter(sw))
            "\n" + sw.toString()
        } ?: ""
        write("ERROR", msg + trace)
    }

    private fun write(level: String, msg: String) {
        val line = "${fmt.format(Date())} [$level] $msg\n"
        try {
            file?.appendText(line)
        } catch (_: Exception) {
        }
    }

    fun read(): String = try {
        file?.takeIf { it.exists() }?.readText() ?: ""
    } catch (e: Exception) {
        "Cannot read log: ${e.message}"
    }

    fun clear() {
        try {
            file?.writeText("")
        } catch (_: Exception) {
        }
    }
}
