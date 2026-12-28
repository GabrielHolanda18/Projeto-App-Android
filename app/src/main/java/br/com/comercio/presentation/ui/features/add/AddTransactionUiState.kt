package br.com.comercio.presentation.ui.features.add

sealed interface AddTransactionUiState {

    data object Idle : AddTransactionUiState

    data object Saving : AddTransactionUiState

    data object AwaitingRecurringEditChoice : AddTransactionUiState

    data object AwaitingRecurringEditStart : AddTransactionUiState

    data class ValidationError(
        val errors: List<TransactionValidationError>
    ) : AddTransactionUiState

    data class SaveError(
        val message: String,
        val cause: Throwable? = null
    ) : AddTransactionUiState

    data object Saved : AddTransactionUiState
}

enum class RecurringEditScope {
    THIS_TRANSACTION,
    THIS_AND_FUTURE
}

sealed interface ReceiptOcrState {

    data object Idle : ReceiptOcrState

    data object Scanning : ReceiptOcrState

    data class Success(val message: String) : ReceiptOcrState

    data class Error(val message: String) : ReceiptOcrState
}
