package com.moaz.fareek

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * مفتاح Gemini بيتخزن مشفّر على الجهاز. مبيتطبعش في اللوج ومبيتحطش في أي ملف بيتشارك.
 */
object ApiKeyStore {

    private const val FILE = "fareek_secret"
    private const val KEY = "gemini_key"
    private const val MODEL = "gemini_model"

    fun secretPrefs(ctx: Context): SharedPreferences = prefs(ctx)

    private fun prefs(ctx: Context): SharedPreferences = try {
        val master = MasterKey.Builder(ctx)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            ctx,
            FILE,
            master,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    } catch (e: Exception) {
        // لو التشفير مش متاح على الجهاز، بنستخدم تخزين خاص بالتطبيق بدل ما نكسر الشغل
        ctx.getSharedPreferences("${FILE}_plain", Context.MODE_PRIVATE)
    }

    fun key(ctx: Context): String = prefs(ctx).getString(KEY, "") ?: ""

    fun setKey(ctx: Context, value: String) {
        prefs(ctx).edit().putString(KEY, value.trim()).apply()
    }

    fun model(ctx: Context): String {
        val v = prefs(ctx).getString(MODEL, "") ?: ""
        return if (v.isBlank()) GeminiApi.DEFAULT_MODEL else v.trim()
    }

    fun setModel(ctx: Context, value: String) {
        prefs(ctx).edit().putString(MODEL, value.trim()).apply()
    }

    fun welcomeSeen(ctx: Context): Boolean = prefs(ctx).getBoolean("welcome_seen", false)

    fun markWelcomeSeen(ctx: Context) {
        prefs(ctx).edit().putBoolean("welcome_seen", true).apply()
    }

    /** آخر 4 حروف بس، للعرض. */
    fun masked(ctx: Context): String {
        val k = key(ctx)
        return when {
            k.isBlank() -> "مفيش مفتاح"
            k.length <= 4 -> "••••"
            else -> "••••" + k.takeLast(4)
        }
    }
}
