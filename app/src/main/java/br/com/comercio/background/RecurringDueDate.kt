package br.com.comercio.background

import br.com.comercio.data.model.RecurringFrequency
import br.com.comercio.data.model.RecurringTransactionEntity
import java.util.Calendar
import java.util.Locale

object RecurringDueDate {
    fun periodKeyFor(frequency: RecurringFrequency, calendar: Calendar): String {
        val year = calendar.get(Calendar.YEAR)
        return when (frequency) {
            RecurringFrequency.MONTHLY -> String.format(Locale.US, "%04d-%02d", year, calendar.get(Calendar.MONTH) + 1)
            RecurringFrequency.WEEKLY -> String.format(Locale.US, "%04d-W%02d", year, calendar.get(Calendar.WEEK_OF_YEAR))
            RecurringFrequency.ANNUAL -> String.format(Locale.US, "%04d", year)
        }
    }

    fun isDueToday(recurring: RecurringTransactionEntity, today: Calendar): Boolean = when (recurring.frequency) {
        RecurringFrequency.MONTHLY -> matchesDay(recurring.dueDay, today)
        RecurringFrequency.ANNUAL -> recurring.dueMonth == today.get(Calendar.MONTH) + 1 && matchesDay(recurring.dueDay, today)
        RecurringFrequency.WEEKLY -> recurring.dueDay == today.get(Calendar.DAY_OF_WEEK)
    }

    private fun matchesDay(dueDay: Int, calendar: Calendar): Boolean =
        minOf(dueDay, calendar.getActualMaximum(Calendar.DAY_OF_MONTH)) == calendar.get(Calendar.DAY_OF_MONTH)
}
