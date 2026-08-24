package br.com.comercio.domain.recurring

import br.com.comercio.data.model.RecurringFrequency
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Test

class RecurringPeriodKeyTest {

    @Test
    fun weeklyKeyUsesIsoWeekYearAtCalendarYearBoundary() {
        assertEquals(
            "2020-W53",
            RecurringPeriodKey.forTimestamp(
                RecurringFrequency.WEEKLY,
                calendar(2021, Calendar.JANUARY, 1)
            )
        )
        assertEquals(
            "2021-W01",
            RecurringPeriodKey.forTimestamp(
                RecurringFrequency.WEEKLY,
                calendar(2021, Calendar.JANUARY, 4)
            )
        )
    }

    @Test
    fun weeklyKeyDoesNotDependOnDefaultCalendarWeekRules() {
        val sundayFirstCalendar = calendar(2021, Calendar.JANUARY, 1).apply {
            firstDayOfWeek = Calendar.SUNDAY
            minimalDaysInFirstWeek = 1
        }

        assertEquals(
            "2020-W53",
            RecurringPeriodKey.forTimestamp(RecurringFrequency.WEEKLY, sundayFirstCalendar)
        )
    }

    private fun calendar(year: Int, month: Int, day: Int): Calendar =
        Calendar.getInstance(
            TimeZone.getTimeZone("America/Sao_Paulo"),
            Locale.forLanguageTag("pt-BR")
        ).apply {
            clear()
            set(year, month, day, 12, 0, 0)
        }
}
