package com.modonmc.app.data

import android.content.Context

/**
 * Language and theme choices, kept in SharedPreferences so the activity can
 * read the language before it builds its context (see MainActivity).
 *
 * Every reader goes through [language] and [theme] so there is exactly one
 * default for each. Before 1.1.1 [language] defaulted to Arabic while the
 * activity fell back to English, which is why a fresh install opened in English
 * with Arabic highlighted in Settings.
 */
class SettingsStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun language(): String = prefs.getString(KEY_LANGUAGE, DEFAULT_LANGUAGE) ?: DEFAULT_LANGUAGE

    fun setLanguage(value: String) {
        prefs.edit().putString(KEY_LANGUAGE, value).apply()
    }

    fun theme(): String = prefs.getString(KEY_THEME, DEFAULT_THEME) ?: DEFAULT_THEME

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
         *
         * This is the default for every reader: the activity's context, the
         * Settings screen and anything else that asks for the stored value.
         */
        const val DEFAULT_LANGUAGE = "en"

        /** Follows the phone until the user picks Light or Dark. */
        const val DEFAULT_THEME = SYSTEM

        const val ARABIC = "ar"
        const val ENGLISH = "en"
        const val LIGHT = "light"
        const val DARK = "dark"
    }
}
