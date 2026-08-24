package br.com.comercio.domain.recurring

import br.com.comercio.data.model.RecurringFrequency
import java.util.Locale

object RecurringPeriodKey {

    fun forTimestamp(frequency: RecurringFrequency, calendar: java.util.Calendar): String {
        val year = calendar.get(java.util.Calendar.YEAR)
        return when (frequency) {
            RecurringFrequency.MONTHLY ->
                String.format(Locale.US, "%04d-%02d", year, calendar.get(java.util.Calendar.MONTH) + 1)
            RecurringFrequency.WEEKLY ->
                String.format(Locale.US, "%04d-W%02d", year, calendar.get(java.util.Calendar.WEEK_OF_YEAR))
            RecurringFrequency.ANNUAL ->
                String.format(Locale.US, "%04d", year)
        }
    }
}
