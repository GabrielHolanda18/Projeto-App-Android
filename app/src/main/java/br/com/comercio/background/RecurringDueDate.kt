package br.com.comercio.background

import br.com.comercio.data.model.RecurringFrequency
import br.com.comercio.data.model.RecurringTransactionEntity
import br.com.comercio.domain.recurring.RecurringPeriodKey
import java.util.Calendar

object RecurringDueDate {
    fun periodKeyFor(frequency: RecurringFrequency, calendar: Calendar): String =
        RecurringPeriodKey.forTimestamp(frequency, calendar)

    fun isDueToday(recurring: RecurringTransactionEntity, today: Calendar): Boolean = when (recurring.frequency) {
        RecurringFrequency.MONTHLY -> matchesDay(recurring.dueDay, today)
        RecurringFrequency.ANNUAL -> recurring.dueMonth == today.get(Calendar.MONTH) + 1 && matchesDay(recurring.dueDay, today)
        RecurringFrequency.WEEKLY -> recurring.dueDay == today.get(Calendar.DAY_OF_WEEK)
    }

    private fun matchesDay(dueDay: Int, calendar: Calendar): Boolean =
        minOf(dueDay, calendar.getActualMaximum(Calendar.DAY_OF_MONTH)) == calendar.get(Calendar.DAY_OF_MONTH)
}
