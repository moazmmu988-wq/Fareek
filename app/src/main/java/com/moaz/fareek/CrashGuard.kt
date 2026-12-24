package com.moaz.fareek

import android.content.Context
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

/**
 * بيحفظ آخر كراش في ملف قبل ما النظام يقفل التطبيق، عشان يبقى فيه أثر يتقرا بعدين.
 */
object CrashGuard {

    fun install(ctx: Context) {
        val app = ctx.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                val sw = StringWriter()
                error.printStackTrace(PrintWriter(sw))
                val f = File(app.filesDir, "crash-last.txt")
                f.writeText("thread=${thread.name}\n\n" + sw.toString())
            } catch (e: Exception) {
            }
            previous?.uncaughtException(thread, error)
        }
    }

    fun lastCrash(ctx: Context): String {
        val f = File(ctx.filesDir, "crash-last.txt")
        return if (f.exists()) f.readText() else ""
    }

    fun clear(ctx: Context) {
        File(ctx.filesDir, "crash-last.txt").delete()
    }
}
