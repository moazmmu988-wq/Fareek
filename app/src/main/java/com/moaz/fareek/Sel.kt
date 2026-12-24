package com.moaz.fareek

import android.content.Context

/** اختيار المبرمج والمراجع، محفوظ عشان يفضل زي ما هو. */
object Sel {
    private const val FILE = "fareek_prefs"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun coder(ctx: Context): Pair<String, String> =
        prefs(ctx).getString("coder_pkg", "")!! to (prefs(ctx).getString("coder_label", "") ?: "")

    fun reviewer(ctx: Context): Pair<String, String> =
        prefs(ctx).getString("reviewer_pkg", "")!! to (prefs(ctx).getString("reviewer_label", "") ?: "")

    fun setCoder(ctx: Context, pkg: String, label: String) {
        prefs(ctx).edit().putString("coder_pkg", pkg).putString("coder_label", label).apply()
    }

    fun setReviewer(ctx: Context, pkg: String, label: String) {
        prefs(ctx).edit().putString("reviewer_pkg", pkg).putString("reviewer_label", label).apply()
    }
}
