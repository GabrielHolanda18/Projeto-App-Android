package br.com.comercio.domain.model

import br.com.comercio.data.model.TransactionEntity

data class TransactionListItem(
    val transaction: TransactionEntity,
    val isProjected: Boolean = false,
    val recurringId: String? = null
)
