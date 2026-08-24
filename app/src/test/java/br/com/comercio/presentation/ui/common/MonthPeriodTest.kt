package br.com.comercio.presentation.ui.common

import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Test

class MonthPeriodTest {

    @Test
    fun boundsKeepsSelectedMonthWhenReferenceDateIsLastDayOfMonth() {
        val reference = calendar(2026, Calendar.JANUARY, 31).timeInMillis
        val (start, end) = requireNotNull(MonthPeriod.FEV.bounds(reference))

        assertEquals(Calendar.FEBRUARY, calendarFor(start).get(Calendar.MONTH))
        assertEquals(1, calendarFor(start).get(Calendar.DAY_OF_MONTH))
        assertEquals(Calendar.MARCH, calendarFor(end).get(Calendar.MONTH))
        assertEquals(1, calendarFor(end).get(Calendar.DAY_OF_MONTH))
    }

    private fun calendar(year: Int, month: Int, day: Int) = Calendar.getInstance().apply {
        clear()
        set(year, month, day)
    }

    private fun calendarFor(timestamp: Long) = Calendar.getInstance().apply {
        timeInMillis = timestamp
    }
}
