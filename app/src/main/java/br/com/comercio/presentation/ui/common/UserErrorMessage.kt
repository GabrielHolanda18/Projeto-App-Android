package br.com.comercio.presentation.ui.common

import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteException
import br.com.comercio.data.local.security.KeyManager
import java.io.IOException

object UserErrorMessage {

    fun from(cause: Throwable, fallback: String): String {
        return cause.causes().firstNotNullOfOrNull { error ->
            when (error) {
                is SQLiteConstraintException ->
                    "Não foi possível salvar porque esse registro já existe."

                is SQLiteException ->
                    "Não foi possível acessar os dados. Tente novamente."

                is KeyManager.KeyManagerException ->
                    "Não foi possível acessar os dados protegidos. Reinicie o aplicativo e tente novamente."

                is SecurityException ->
                    "O aplicativo não tem permissão para concluir esta operação."

                is IOException ->
                    "Não foi possível acessar o armazenamento. Tente novamente."

                else -> null
            }
        } ?: fallback
    }

    private fun Throwable.causes(): Sequence<Throwable> = sequence {
        val visited = mutableSetOf<Throwable>()
        var current: Throwable? = this@causes
        while (current != null && visited.add(current)) {
            yield(current)
            current = current.cause
        }
    }
}
