package br.com.comercio.background

import br.com.comercio.data.model.RecurringFrequency
import br.com.comercio.data.model.RecurringTransactionEntity
import br.com.comercio.data.model.TransactionType
import java.math.BigDecimal
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecurringDueDateTest {

    @Test
    fun monthlyDayThirtyOneFallsOnLastDayOfShortMonth() {
        val recurring = recurring(RecurringFrequency.MONTHLY, 31)

        assertTrue(RecurringDueDate.isDueToday(recurring, calendar(2026, Calendar.FEBRUARY, 28)))
        assertFalse(RecurringDueDate.isDueToday(recurring, calendar(2026, Calendar.FEBRUARY, 27)))
    }

    @Test
    fun weeklyUsesCalendarDayOfWeek() {
        val today = calendar(2026, Calendar.AUGUST, 17)
        val recurring = recurring(RecurringFrequency.WEEKLY, today.get(Calendar.DAY_OF_WEEK))

        assertTrue(RecurringDueDate.isDueToday(recurring, today))
    }

    @Test
    fun annualRequiresMatchingMonth() {
        val recurring = recurring(RecurringFrequency.ANNUAL, 21, dueMonth = Calendar.AUGUST + 1)

        assertTrue(RecurringDueDate.isDueToday(recurring, calendar(2026, Calendar.AUGUST, 21)))
        assertFalse(RecurringDueDate.isDueToday(recurring, calendar(2026, Calendar.SEPTEMBER, 21)))
    }

    @Test
    fun periodKeyMatchesFrequency() {
        val today = calendar(2026, Calendar.AUGUST, 21)

        assertEquals("2026-08", RecurringDueDate.periodKeyFor(RecurringFrequency.MONTHLY, today))
        assertEquals("2026", RecurringDueDate.periodKeyFor(RecurringFrequency.ANNUAL, today))
    }

    private fun recurring(
        frequency: RecurringFrequency,
        dueDay: Int,
        dueMonth: Int? = null
    ) = RecurringTransactionEntity.create(
        name = "Teste",
        amount = BigDecimal.ONE,
        dueDay = dueDay,
        dueMonth = dueMonth,
        category = "Categoria",
        type = TransactionType.EXPENSE,
        frequency = frequency
    )

    private fun calendar(year: Int, month: Int, day: Int) = Calendar.getInstance().apply {
        clear()
        set(year, month, day)
    }
}
