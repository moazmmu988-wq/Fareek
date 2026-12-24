package com.moaz.fareek

import android.content.Context

/** اختيار الأدوار التلاتة، محفوظ عشان يفضل زي ما هو. */
object Sel {
    private const val FILE = "fareek_prefs"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun get(ctx: Context, role: String): RoleCfg = RoleCfg(
        pkg = prefs(ctx).getString("${role}_pkg", "") ?: "",
        label = prefs(ctx).getString("${role}_label", "") ?: "",
        brain = prefs(ctx).getBoolean("${role}_brain", false)
    )

    fun set(ctx: Context, role: String, cfg: RoleCfg) {
        prefs(ctx).edit()
            .putString("${role}_pkg", cfg.pkg)
            .putString("${role}_label", cfg.label)
            .putBoolean("${role}_brain", cfg.brain)
            .apply()
    }
}
