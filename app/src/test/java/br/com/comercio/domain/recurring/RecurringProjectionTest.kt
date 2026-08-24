package br.com.comercio.domain.recurring

import br.com.comercio.data.model.RecurringFrequency
import br.com.comercio.data.model.RecurringTransactionEntity
import br.com.comercio.data.model.RecurringTransactionVersionEntity
import br.com.comercio.data.model.TransactionType
import java.math.BigDecimal
import java.util.Calendar
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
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
        ).copy(createdAt = calendar(2026, Calendar.AUGUST, 1).timeInMillis)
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

    @Test
    fun usesOldVersionBeforeEffectiveMonthAndNewVersionAfterIt() {
        val recurring = RecurringTransactionEntity.create(
            name = "Salario",
            amount = BigDecimal("811.00"),
            dueDay = 6,
            category = "Salario",
            type = TransactionType.INCOME,
            frequency = RecurringFrequency.MONTHLY
        )
        val november = calendar(2026, Calendar.NOVEMBER, 1).timeInMillis
        val december = calendar(2026, Calendar.DECEMBER, 1).timeInMillis
        val january = calendar(2027, Calendar.JANUARY, 1).timeInMillis
        val changed = RecurringTransactionVersionEntity.from(
            recurring.copy(amount = BigDecimal("900.00")),
            effectiveAt = november
        )

        val projections = RecurringProjection.project(
            recurring = recurring,
            start = calendar(2026, Calendar.OCTOBER, 1).timeInMillis,
            end = january,
            today = calendar(2026, Calendar.OCTOBER, 1),
            versions = listOf(
                RecurringTransactionVersionEntity.from(recurring, octoberStart()),
                changed
            )
        )

        assertEquals(
            listOf(BigDecimal("811.00"), BigDecimal("900.00"), BigDecimal("900.00")),
            projections.map { it.amount }
        )
    }

    @Test
    fun doesNotProjectBeforeRecurringCreation() {
        val recurring = RecurringTransactionEntity.create(
            name = "Aluguel",
            amount = BigDecimal("1250.00"),
            dueDay = 5,
            category = "Moradia",
            type = TransactionType.EXPENSE,
            frequency = RecurringFrequency.MONTHLY
        ).copy(createdAt = calendar(2026, Calendar.OCTOBER, 1).timeInMillis)

        val projections = RecurringProjection.project(
            recurring = recurring,
            start = calendar(2026, Calendar.SEPTEMBER, 1).timeInMillis,
            end = calendar(2026, Calendar.OCTOBER, 1).timeInMillis,
            today = calendar(2026, Calendar.AUGUST, 20)
        )

        assertTrue(projections.isEmpty())
    }

    private fun calendar(year: Int, month: Int, day: Int) = Calendar.getInstance().apply {
        clear()
        set(year, month, day)
    }

    private fun octoberStart() = calendar(2026, Calendar.OCTOBER, 1).timeInMillis
}
