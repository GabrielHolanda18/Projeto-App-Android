package br.com.comercio.presentation.ui.features.establishment

data class EstablishmentUiState(
    val input: String = "",
    val protectionEnabled: Boolean = true,
    val isSaving: Boolean = false,
    val saved: Boolean = false,
    val isExportingPdf: Boolean = false,
    val error: String? = null
)
