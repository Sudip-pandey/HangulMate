package com.hangulmate

import android.content.Context
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

/**
 * Last-resort crash visibility: an uncaught exception used to kill the app
 * from a white screen with no clue (Oppo A92 / Android 11 startup crash).
 * Now the stack trace is written to filesDir/crash.txt and MainActivity
 * shows it on the next launch, so a screenshot gives the exact cause.
 */
object CrashReporter {

    private const val FILE_NAME = "crash.txt"

    fun install(context: Context) {
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val sw = StringWriter()
                throwable.printStackTrace(PrintWriter(sw))
                File(appContext.filesDir, FILE_NAME).writeText(
                    "HangulMate crash\n" +
                        "Thread: ${thread.name}\n" +
                        "Android: ${android.os.Build.VERSION.RELEASE} " +
                        "(API ${android.os.Build.VERSION.SDK_INT})\n" +
                        "Device: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}\n\n" +
                        sw.toString(),
                )
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    fun read(context: Context): String? = runCatching {
        val f = File(context.filesDir, FILE_NAME)
        if (f.exists()) f.readText().take(8000) else null
    }.getOrNull()

    fun clear(context: Context) {
        runCatching { File(context.filesDir, FILE_NAME).delete() }
    }
}
