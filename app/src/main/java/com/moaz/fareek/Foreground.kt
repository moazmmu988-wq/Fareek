package com.moaz.fareek

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper

/** بيتابع التطبيق اللي في المقدمة عشان نعرف لو المستخدم غيّر التطبيق في نص الشغل. */
object Foreground {

    @Volatile
    var packageName: String = ""
        private set

    private var service: FareekService? = null

    fun attach(s: FareekService) {
        service = s
        refresh()
    }

    fun detach(s: FareekService) {
        if (service === s) service = null
    }

    fun set(pkg: String) {
        packageName = pkg
    }

    /** قراية مباشرة من الشاشة الحالية (أدق من الأحداث). */
    fun refresh(): String {
        val s = service ?: return packageName
        val pkg = try {
            s.rootInActiveWindow?.packageName?.toString()
        } catch (e: Exception) {
            null
        }
        if (!pkg.isNullOrBlank()) packageName = pkg
        return packageName
    }

    fun launch(ctx: Context, pkg: String): Boolean {
        val intent = ctx.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        return try {
            ctx.startActivity(intent)
            true
        } catch (e: Exception) {
            false
        }
    }

    fun bringToFront(ctx: Context, pkg: String) {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            setPackage(pkg)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        }
        try {
            ctx.startActivity(intent)
        } catch (e: Exception) {
            launch(ctx, pkg)
        }
        Handler(Looper.getMainLooper()).postDelayed({ refresh() }, 400)
    }
}
