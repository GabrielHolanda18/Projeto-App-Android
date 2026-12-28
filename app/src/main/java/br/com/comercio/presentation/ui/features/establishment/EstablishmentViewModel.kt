package br.com.comercio.presentation.ui.features.establishment

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import br.com.comercio.data.repository.RepositoryProvider
import br.com.comercio.domain.repository.AppSecurityRepository
import br.com.comercio.domain.repository.EstablishmentRepository
import br.com.comercio.presentation.ui.common.UserErrorMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class EstablishmentViewModel(
    private val repository: EstablishmentRepository,
    private val securityRepository: AppSecurityRepository
) : ViewModel() {

    private val _uiState: MutableStateFlow<EstablishmentUiState> =
        MutableStateFlow(
            EstablishmentUiState(
                input = repository.read().orEmpty(),
                protectionEnabled = securityRepository.isProtectionEnabled()
            )
        )
    val uiState: StateFlow<EstablishmentUiState> = _uiState.asStateFlow()

    fun onNameChange(value: String) {
        _uiState.update { it.copy(input = value, error = null) }
    }

    fun onProtectionChanged(enabled: Boolean, onSuccess: () -> Unit = {}) {
        if (_uiState.value.protectionEnabled == enabled) return

        securityRepository.setProtectionEnabled(enabled)
            .onSuccess {
                _uiState.update { it.copy(protectionEnabled = enabled, error = null) }
                onSuccess()
            }
            .onFailure { cause ->
                _uiState.update {
                    it.copy(
                        error = UserErrorMessage.from(
                            cause,
                            "Não foi possível alterar a proteção do aplicativo."
                        )
                    )
                }
            }
    }

    fun onSave() {
        if (_uiState.value.isSaving) return

        val name = _uiState.value.input.trim()
        if (name.isBlank() || name.length > MAX_LENGTH) {
            _uiState.update {
                it.copy(error = "O nome deve ter entre 1 e $MAX_LENGTH caracteres.")
            }
            return
        }

        _uiState.update { it.copy(isSaving = true, error = null) }
        repository.save(name)
            .onSuccess {
                _uiState.update { it.copy(isSaving = false, saved = true) }
            }
            .onFailure { cause ->
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        error = UserErrorMessage.from(
                            cause,
                            "Não foi possível salvar o nome."
                        )
                    )
                }
            }
    }

    fun onProtectionChangeError(message: String) {
        _uiState.update { it.copy(error = message) }
    }

    fun onSavedHandled() {
        _uiState.update { it.copy(saved = false) }
    }

    fun onPdfExportStarted() {
        _uiState.update { it.copy(isExportingPdf = true) }
    }

    fun onPdfExportFinished() {
        _uiState.update { it.copy(isExportingPdf = false) }
    }

    fun savedEstablishmentName(): String? = repository.read()

    companion object {
        private const val MAX_LENGTH = 40

        val Factory = viewModelFactory {
            initializer {
                val context = checkNotNull(this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]) {
                    "Application não disponível"
                }
                EstablishmentViewModel(
                    repository = RepositoryProvider.provideEstablishmentRepository(context),
                    securityRepository = RepositoryProvider.provideAppSecurityRepository(context)
                )
            }
        }
    }
}
