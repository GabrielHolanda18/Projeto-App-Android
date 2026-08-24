package br.com.comercio.data.local.preferences

import android.content.Context

object AppSecurityPreferences {

    private const val PREFERENCES_NAME = "br.com.comercio.preferences"
    private const val KEY_SETUP_COMPLETED = "initial_setup_completed"
    private const val KEY_PROTECTION_ENABLED = "app_protection_enabled"

    fun isSetupCompleted(context: Context): Boolean = preferences(context).contains(KEY_SETUP_COMPLETED) &&
        preferences(context).getBoolean(KEY_SETUP_COMPLETED, false)

    fun isProtectionEnabled(context: Context): Boolean =
        preferences(context).getBoolean(KEY_PROTECTION_ENABLED, true)

    fun completeSetup(context: Context, protectionEnabled: Boolean): Boolean =
        preferences(context).edit()
            .putBoolean(KEY_SETUP_COMPLETED, true)
            .putBoolean(KEY_PROTECTION_ENABLED, protectionEnabled)
            .commit()

    fun setProtectionEnabled(context: Context, enabled: Boolean): Boolean =
        preferences(context).edit()
            .putBoolean(KEY_PROTECTION_ENABLED, enabled)
            .commit()

    private fun preferences(context: Context) = context.applicationContext
        .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
}
