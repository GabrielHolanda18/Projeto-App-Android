package br.com.comercio.domain.recurring

import br.com.comercio.data.model.RecurringFrequency
import java.util.Locale

object RecurringPeriodKey {

    fun forTimestamp(frequency: RecurringFrequency, calendar: java.util.Calendar): String {
        val year = calendar.get(java.util.Calendar.YEAR)
        return when (frequency) {
            RecurringFrequency.MONTHLY ->
                String.format(Locale.US, "%04d-%02d", year, calendar.get(java.util.Calendar.MONTH) + 1)
            RecurringFrequency.WEEKLY -> {
                val isoCalendar = (calendar.clone() as java.util.Calendar).apply {
                    firstDayOfWeek = java.util.Calendar.MONDAY
                    minimalDaysInFirstWeek = 4
                }
                String.format(
                    Locale.US,
                    "%04d-W%02d",
                    isoCalendar.weekYear,
                    isoCalendar.get(java.util.Calendar.WEEK_OF_YEAR)
                )
            }
            RecurringFrequency.ANNUAL ->
                String.format(Locale.US, "%04d", year)
        }
    }
}
