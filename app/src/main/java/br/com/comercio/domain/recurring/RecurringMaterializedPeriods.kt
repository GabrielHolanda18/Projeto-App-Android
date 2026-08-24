package br.com.comercio.domain.recurring

import br.com.comercio.data.model.RecurringTransactionEntity
import br.com.comercio.data.model.TransactionEntity
import java.util.Calendar

object RecurringMaterializedPeriods {

    fun from(
        transactions: List<TransactionEntity>,
        recurringTransactions: List<RecurringTransactionEntity>
    ): Set<String> {
        val recurringById = recurringTransactions.associateBy { it.id }
        return transactions.mapNotNull { transaction ->
            val recurringId = transaction.recurringTransactionId ?: return@mapNotNull null
            val periodKey = transaction.recurringPeriodKey ?: recurringById[recurringId]
                ?.let { recurring ->
                    val calendar = Calendar.getInstance().apply {
                        timeInMillis = transaction.timestamp
                    }
                    RecurringPeriodKey.forTimestamp(recurring.frequency, calendar)
                }
                ?: return@mapNotNull null
            "$recurringId|$periodKey"
        }.toSet()
    }
}
