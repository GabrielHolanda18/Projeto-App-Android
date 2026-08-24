package br.com.comercio.domain.recurring

import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Test

class RecurringEffectivePeriodTest {

    @Test
    fun currentAndNextMonthStartAreSeparated() {
        val timestamp = Calendar.getInstance().apply {
            clear()
            set(2026, Calendar.NOVEMBER, 18, 14, 30)
        }.timeInMillis

        val current = Calendar.getInstance().apply {
            timeInMillis = RecurringEffectivePeriod.monthStart(timestamp)
        }
        val next = Calendar.getInstance().apply {
            timeInMillis = RecurringEffectivePeriod.monthStart(timestamp, 1)
        }

        assertEquals(1, current.get(Calendar.DAY_OF_MONTH))
        assertEquals(Calendar.NOVEMBER, current.get(Calendar.MONTH))
        assertEquals(Calendar.DECEMBER, next.get(Calendar.MONTH))
    }
}
