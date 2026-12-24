package com.moaz.fareek

import android.content.Context

/** أربع خانات مفاتيح، مشفّرة على الجهاز، وكل دور ليه خانة. */
object ApiKeys {

    const val SLOTS = 4

    private fun prefs(ctx: Context) = ApiKeyStore.secretPrefs(ctx)

    fun key(ctx: Context, slot: Int): String = prefs(ctx).getString("key$slot", "") ?: ""

    fun setKey(ctx: Context, slot: Int, value: String) {
        prefs(ctx).edit().putString("key$slot", value.trim()).apply()
    }

    fun all(ctx: Context): List<String> = (0 until SLOTS).map { key(ctx, it) }

    fun masked(ctx: Context, slot: Int): String {
        val k = key(ctx, slot)
        return when {
            k.isBlank() -> "فاضي"
            k.length <= 4 -> "••••"
            else -> "••••" + k.takeLast(4)
        }
    }

    /** خانة الدور: مخطط 0، مبرمج 1، مراجع 2، والرابعة احتياطي. */
    fun slotFor(ctx: Context, role: String): Int {
        val saved = prefs(ctx).getInt("slot_$role", -1)
        if (saved in 0 until SLOTS) return saved
        return when (role) {
            "المخطط" -> 0
            "المبرمج" -> 1
            else -> 2
        }
    }

    fun setSlotFor(ctx: Context, role: String, slot: Int) {
        prefs(ctx).edit().putInt("slot_$role", slot.coerceIn(0, SLOTS - 1)).apply()
    }
}
