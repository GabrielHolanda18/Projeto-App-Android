package br.com.comercio.data.local.preferences

import android.content.Context

object EstablishmentNameStore {

    private const val PREFERENCES_NAME = "br.com.comercio.preferences"
    private const val KEY_NAME = "establishment_name"
    private const val MAX_LENGTH = 40

    fun read(context: Context): String? {
        return context.applicationContext
            .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
            .getString(KEY_NAME, null)
    }

    fun write(context: Context, name: String) {
        require(name.isNotBlank()) { "O nome do estabelecimento não pode ficar em branco." }
        require(name.length <= MAX_LENGTH) { "O nome deve ter no máximo $MAX_LENGTH caracteres." }
        val committed = context.applicationContext
            .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_NAME, name.trim())
            .commit()
        if (!committed) {
            error("Falha ao persistir o nome do estabelecimento.")
        }
    }
}