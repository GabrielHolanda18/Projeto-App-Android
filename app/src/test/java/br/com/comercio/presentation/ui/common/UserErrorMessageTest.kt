package br.com.comercio.presentation.ui.common

import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Test

class UserErrorMessageTest {

    @Test
    fun unknownErrorUsesFallbackWithoutExposingTechnicalMessage() {
        val message = UserErrorMessage.from(
            cause = IllegalStateException("internal details"),
            fallback = "Não foi possível concluir a operação."
        )

        assertEquals("Não foi possível concluir a operação.", message)
    }

    @Test
    fun storageErrorUsesFriendlyMessage() {
        val message = UserErrorMessage.from(
            cause = IOException("disk details"),
            fallback = "Não foi possível concluir a operação."
        )

        assertEquals("Não foi possível acessar o armazenamento. Tente novamente.", message)
    }
}
