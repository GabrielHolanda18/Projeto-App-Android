package br.com.comercio.presentation.ui.features.establishment

import br.com.comercio.domain.repository.AppSecurityRepository
import br.com.comercio.domain.repository.EstablishmentRepository
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EstablishmentViewModelTest {

    @Test
    fun prefillComesFromSavedName() {
        val repository = mockk<EstablishmentRepository>()
        val securityRepository = securityRepository()
        every { repository.read() } returns "Padaria do Zé"

        val viewModel = EstablishmentViewModel(repository, securityRepository)

        assertEquals("Padaria do Zé", viewModel.uiState.value.input)
    }

    @Test
    fun savePersistsTrimmedNameAndEmitsSaved() {
        val repository = mockk<EstablishmentRepository>()
        val securityRepository = securityRepository()
        every { repository.read() } returns null
        every { repository.save("Padaria do Zé") } returns Result.success(Unit)

        val viewModel = EstablishmentViewModel(repository, securityRepository)
        viewModel.onNameChange("  Padaria do Zé  ")
        viewModel.onSave()

        verify(exactly = 1) { repository.save("Padaria do Zé") }
        assertTrue(viewModel.uiState.value.saved)
        assertFalse(viewModel.uiState.value.isSaving)
    }

    @Test
    fun blankNameIsRejectedAndNeverSaved() {
        val repository = mockk<EstablishmentRepository>()
        val securityRepository = securityRepository()
        every { repository.read() } returns null

        val viewModel = EstablishmentViewModel(repository, securityRepository)
        viewModel.onNameChange("   ")
        viewModel.onSave()

        verify(exactly = 0) { repository.save(any()) }
        assertNotNull(viewModel.uiState.value.error)
    }

    @Test
    fun protectionPreferenceCanBeChanged() {
        val repository = mockk<EstablishmentRepository>()
        val securityRepository = securityRepository()
        every { repository.read() } returns null
        every { securityRepository.setProtectionEnabled(false) } returns Result.success(Unit)

        val viewModel = EstablishmentViewModel(repository, securityRepository)
        viewModel.onProtectionChanged(false)

        verify(exactly = 1) { securityRepository.setProtectionEnabled(false) }
        assertFalse(viewModel.uiState.value.protectionEnabled)
    }

    private fun securityRepository(): AppSecurityRepository = mockk {
        every { isProtectionEnabled() } returns true
    }
}
