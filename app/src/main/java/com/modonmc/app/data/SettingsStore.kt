package com.modonmc.app.data

import android.content.Context

/**
 * Language and theme choices, kept in SharedPreferences so the activity can
 * read the language before it builds its context (see MainActivity).
 */
class SettingsStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun language(): String = prefs.getString(KEY_LANGUAGE, ARABIC) ?: ARABIC

    fun setLanguage(value: String) {
        prefs.edit().putString(KEY_LANGUAGE, value).apply()
    }

    fun theme(): String = prefs.getString(KEY_THEME, SYSTEM) ?: SYSTEM

    fun setTheme(value: String) {
        prefs.edit().putString(KEY_THEME, value).apply()
    }

    companion object {
        const val PREFS = "modon_settings"
        const val KEY_LANGUAGE = "language"
        const val KEY_THEME = "theme"

        const val SYSTEM = "system"

        /**
         * English on first run. English is the default resource set in
         * res/values and Arabic is the alternative in res/values-ar, so a phone
         * whose system language is neither still opens in English.
         * Changeable in Settings.
         */
        const val DEFAULT_LANGUAGE = "en"
        const val ARABIC = "ar"
        const val ENGLISH = "en"
        const val LIGHT = "light"
        const val DARK = "dark"
    }
}
