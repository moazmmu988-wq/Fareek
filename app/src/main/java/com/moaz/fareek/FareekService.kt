package com.moaz.fareek

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

/**
 * الخدمة اللي بتقرا الشاشة وتكتب فيها.
 * بتشتغل بس لما المستخدم يفعّلها من إعدادات إمكانية الوصول.
 */
class FareekService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        Foreground.attach(this)
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        Foreground.detach(this)
        super.onDestroy()
    }

    override fun onInterrupt() {
        // مفيش حاجة مطلوبة هنا
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val pkg = event.packageName?.toString()
            if (!pkg.isNullOrBlank()) Foreground.set(pkg)
        }
    }

    companion object {
        @Volatile
        var instance: FareekService? = null

        fun isRunning(): Boolean = instance != null
    }
}
