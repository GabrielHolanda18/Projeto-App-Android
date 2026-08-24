package br.com.comercio.data.local.preferences

import android.content.Context

object ThemePreferenceStore {

    private const val PREFERENCES_NAME = "br.com.comercio.preferences"
    private const val KEY_DARK_THEME_ENABLED = "dark_theme_enabled"

    fun isDarkThemeEnabled(context: Context): Boolean = preferences(context)
        .getBoolean(KEY_DARK_THEME_ENABLED, false)

    fun setDarkThemeEnabled(context: Context, enabled: Boolean): Boolean = preferences(context)
        .edit()
        .putBoolean(KEY_DARK_THEME_ENABLED, enabled)
        .commit()

    private fun preferences(context: Context) = context.applicationContext
        .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
}
