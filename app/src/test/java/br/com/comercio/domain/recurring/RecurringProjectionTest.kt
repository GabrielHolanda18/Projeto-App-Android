package br.com.comercio.domain.recurring

import br.com.comercio.data.model.RecurringFrequency
import br.com.comercio.data.model.RecurringTransactionEntity
import br.com.comercio.data.model.TransactionType
import java.math.BigDecimal
import java.util.Calendar
import org.junit.Assert.assertTrue
import org.junit.Test

class RecurringProjectionTest {

    @Test
    fun doesNotProjectPeriodThatAlreadyHasRealTransaction() {
        val recurring = RecurringTransactionEntity.create(
            name = "Salário",
            amount = BigDecimal("850.00"),
            dueDay = 6,
            category = "Salário",
            type = TransactionType.INCOME,
            frequency = RecurringFrequency.MONTHLY
        )
        val start = calendar(2026, Calendar.SEPTEMBER, 1).timeInMillis
        val end = calendar(2026, Calendar.OCTOBER, 1).timeInMillis

        val projections = RecurringProjection.project(
            recurring = recurring,
            start = start,
            end = end,
            today = calendar(2026, Calendar.AUGUST, 20),
            materializedPeriodKeys = setOf("${recurring.id}|2026-09")
        )

        assertTrue(projections.isEmpty())
    }

    private fun calendar(year: Int, month: Int, day: Int) = Calendar.getInstance().apply {
        clear()
        set(year, month, day)
    }
}
