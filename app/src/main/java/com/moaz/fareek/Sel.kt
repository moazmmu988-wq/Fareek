package com.moaz.fareek

import android.content.Context

/** اختيار الأدوار التلاتة، محفوظ عشان يفضل زي ما هو. */
object Sel {
    private const val FILE = "fareek_prefs"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun get(ctx: Context, role: String): RoleCfg = RoleCfg(
        pkg = prefs(ctx).getString("${role}_pkg", "") ?: "",
        label = prefs(ctx).getString("${role}_label", "") ?: "",
        mode = prefs(ctx).getString("${role}_mode", "") ?: ""
    ).let { if (it.mode.isBlank()) it.copy(mode = MODE_API) else it }

    fun platform(ctx: Context): String = prefs(ctx).getString("platform", "auto") ?: "auto"

    fun setPlatform(ctx: Context, id: String) {
        prefs(ctx).edit().putString("platform", id).apply()
    }

    fun set(ctx: Context, role: String, cfg: RoleCfg) {
        prefs(ctx).edit()
            .putString("${role}_pkg", cfg.pkg)
            .putString("${role}_label", cfg.label)
            .putString("${role}_mode", cfg.mode)
            .apply()
    }
}
