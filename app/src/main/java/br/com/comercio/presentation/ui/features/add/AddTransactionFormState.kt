package br.com.comercio.presentation.ui.features.add

import br.com.comercio.data.model.RecurringFrequency
import br.com.comercio.data.model.TransactionType

data class AddTransactionFormState(
    val type: TransactionType = TransactionType.EXPENSE,
    val amountText: String = "",
    val categoryText: String = "",
    val descriptionText: String = "",
    val editingId: String? = null,
    val isRecurring: Boolean = false,
    val frequency: RecurringFrequency = RecurringFrequency.MONTHLY,
    val dueDay: Int = 1,
    val dueMonth: Int? = null,
    val linkedRecurringId: String? = null,
    val receiptDateMillis: Long? = null
)
