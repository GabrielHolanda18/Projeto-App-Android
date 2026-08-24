package br.com.comercio.presentation.ui.features.recurring

import br.com.comercio.data.model.RecurringFrequency
import br.com.comercio.data.model.TransactionType

data class RecurringFormState(
    val name: String = "",
    val amountText: String = "",
    val category: String = "",
    val type: TransactionType = TransactionType.EXPENSE,
    val frequency: RecurringFrequency = RecurringFrequency.MONTHLY,
    val dueDay: Int = 1,
    val dueMonth: Int? = null,
    val createInitialOccurrence: Boolean = false,
    val editingId: String? = null
)
