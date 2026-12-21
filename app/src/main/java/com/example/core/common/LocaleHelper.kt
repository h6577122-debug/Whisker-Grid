package com.example.core.common

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale

data class LanguageOption(
    val tag: String,
    val nativeLabel: String
)

object LocaleHelper {
    private const val PREFS_NAME = "whisker_locale_prefs"
    private const val KEY_LANG = "preferred_language"

    val SUPPORTED_LANGUAGES: List<LanguageOption> = listOf(
        LanguageOption("", "System"),
        LanguageOption("en", "English"),
        LanguageOption("es", "Español"),
        LanguageOption("pt", "Português"),
        LanguageOption("id", "Bahasa Indonesia"),
        LanguageOption("tr", "Türkçe")
    )

    fun normalizeTag(tag: String): String {
        val clean = tag.trim().lowercase(Locale.ROOT)
        return when (clean) {
            "in", "id" -> "id"
            "en", "es", "pt", "tr" -> clean
            else -> ""
        }
    }

    fun getStoredLanguageTag(context: Context): String {
        val raw = runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_LANG, "")
                .orEmpty()
        }.getOrDefault("")
        return normalizeTag(raw)
    }

    /**
     * Persists user language choice synchronously so [wrapContext] applies on next launch,
     * and updates system per-app locales on Android 13+.
     */
    fun applyLanguage(context: Context, tag: String): Boolean {
        val normalized = normalizeTag(tag)
        val previous = getStoredLanguageTag(context)
        runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_LANG, normalized)
                .apply()
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                val manager = context.getSystemService(LocaleManager::class.java)
                val list = if (normalized.isEmpty()) {
                    LocaleList.getEmptyLocaleList()
                } else {
                    LocaleList.forLanguageTags(normalized)
                }
                manager?.applicationLocales = list
            }
        }
        return previous != normalized
    }

    fun wrapContext(base: Context): Context {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return base
        }
        val tag = getStoredLanguageTag(base)
        if (tag.isEmpty()) return base
        val locale = Locale.forLanguageTag(tag)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLocales(LocaleList(locale))
        return base.createConfigurationContext(config)
    }
}
