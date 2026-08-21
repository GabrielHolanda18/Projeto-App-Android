package br.com.comercio.presentation.ui.features.recurring

sealed class RecurringUiState {
    data object Idle : RecurringUiState()
    data object Saving : RecurringUiState()
    data object Saved : RecurringUiState()
    data class SaveError(val message: String, val cause: Throwable? = null) : RecurringUiState()
}
