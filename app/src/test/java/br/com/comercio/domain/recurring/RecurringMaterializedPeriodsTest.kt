package br.com.comercio.domain.recurring

import br.com.comercio.data.model.RecurringFrequency
import br.com.comercio.data.model.RecurringTransactionEntity
import br.com.comercio.data.model.TransactionEntity
import br.com.comercio.data.model.TransactionType
import java.math.BigDecimal
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Test

class RecurringMaterializedPeriodsTest {

    @Test
    fun derivesPeriodForLegacyTransactionWithoutPeriodKey() {
        val recurring = recurring()
        val transaction = TransactionEntity.create(
            type = TransactionType.INCOME,
            amount = BigDecimal("850.00"),
            category = "Salário",
            timestamp = calendar(2026, Calendar.SEPTEMBER, 6).timeInMillis,
            recurringTransactionId = recurring.id
        )

        val periods = RecurringMaterializedPeriods.from(
            transactions = listOf(transaction),
            recurringTransactions = listOf(recurring)
        )

        assertEquals(setOf("${recurring.id}|2026-09"), periods)
    }

    private fun recurring() = RecurringTransactionEntity.create(
        name = "Salário",
        amount = BigDecimal("850.00"),
        dueDay = 6,
        category = "Salário",
        type = TransactionType.INCOME,
        frequency = RecurringFrequency.MONTHLY
    )

    private fun calendar(year: Int, month: Int, day: Int) = Calendar.getInstance().apply {
        clear()
        set(year, month, day)
    }
}
