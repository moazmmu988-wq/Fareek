package com.moaz.fareek

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale

/** تفضيلات الشكل: اللغة والثيم ولون التمييز والحركة والمنصة. */
object UiPrefs {

    private fun p(ctx: Context) = ctx.getSharedPreferences("fareek_ui", Context.MODE_PRIVATE)

    // language: "ar" | "en"
    fun language(ctx: Context): String = p(ctx).getString("language", "ar") ?: "ar"
    fun setLanguage(ctx: Context, v: String) = p(ctx).edit().putString("language", v).apply()

    // theme: "dark" | "light" | "system"
    fun theme(ctx: Context): String = p(ctx).getString("theme", "dark") ?: "dark"
    fun setTheme(ctx: Context, v: String) = p(ctx).edit().putString("theme", v).apply()

    // accent: "indigo" | "violet" | "emerald" | "amber"
    fun accent(ctx: Context): String = p(ctx).getString("accent", "blue") ?: "blue"
    fun setAccent(ctx: Context, v: String) = p(ctx).edit().putString("accent", v).apply()

    // motion: "full" | "reduced"
    fun motion(ctx: Context): String = p(ctx).getString("motion", "full") ?: "full"
    fun setMotion(ctx: Context, v: String) = p(ctx).edit().putString("motion", v).apply()
    fun motionReduced(ctx: Context): Boolean = motion(ctx) == "reduced"

    // background: "midnight" | "black" | "brown"
    fun background(ctx: Context): String = p(ctx).getString("background", "midnight") ?: "midnight"
    fun setBackground(ctx: Context, v: String) = p(ctx).edit().putString("background", v).apply()

    fun platform(ctx: Context): String = p(ctx).getString("platform", "auto") ?: "auto"
    fun setPlatform(ctx: Context, v: String) = p(ctx).edit().putString("platform", v).apply()

    /** بيغلّف السياق بلغة التطبيق، شغال على كل الإصدارات. */
    fun wrap(base: Context): Context {
        val code = language(base)
        val locale = Locale(code)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        if (Build.VERSION.SDK_INT >= 24) {
            config.setLocales(LocaleList(locale))
        } else {
            @Suppress("DEPRECATION")
            config.locale = locale
        }
        return base.createConfigurationContext(config)
    }
}
