package br.com.comercio.presentation.ui.features.metrics

import br.com.comercio.data.local.database.dao.MonthlyExpenseTotal
import java.math.BigDecimal
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MetricsPeriodMapperTest {

    @Test
    fun buildsSixMonthsAndFillsMissingPeriodsWithZero() {
        val reference = calendar(2026, Calendar.AUGUST, 15).timeInMillis
        val totals = listOf(
            MonthlyExpenseTotal("2026-03", BigDecimal("80.00")),
            MonthlyExpenseTotal("2026-06", BigDecimal("150.00")),
            MonthlyExpenseTotal("2026-08", BigDecimal("250.00"))
        )

        val result = MetricsPeriodMapper.toMetricsData(totals, reference)

        assertEquals(listOf("Mar", "Abr", "Mai", "Jun", "Jul", "Ago"), result.months.map { it.month })
        assertEquals(BigDecimal.ZERO, result.months[1].total)
        assertEquals(BigDecimal("150.00"), result.months[3].total)
        assertEquals(BigDecimal("250.00"), result.months.last().total)
        assertTrue(result.months.last().isCurrentMonth)
        assertFalse(result.months.dropLast(1).any { it.isCurrentMonth })
        assertTrue(result.hasExpenses)
    }

    @Test
    fun rangeStartsFiveMonthsBeforeAndEndsAfterCurrentMonth() {
        val reference = calendar(2026, Calendar.AUGUST, 15).timeInMillis

        val range = MetricsPeriodMapper.range(reference)

        assertEquals(calendar(2026, Calendar.MARCH, 1).timeInMillis, range.first)
        assertEquals(calendar(2026, Calendar.SEPTEMBER, 1).timeInMillis, range.second)
    }

    @Test
    fun supportsThreeAndTwelveMonthComparisonPeriods() {
        val reference = calendar(2026, Calendar.AUGUST, 15).timeInMillis

        val threeMonths = MetricsPeriodMapper.toMetricsData(
            totals = emptyList(),
            referenceMillis = reference,
            period = MetricsPeriod.THREE_MONTHS
        )
        val twelveMonthRange = MetricsPeriodMapper.range(
            referenceMillis = reference,
            period = MetricsPeriod.TWELVE_MONTHS
        )

        assertEquals(listOf("Jun", "Jul", "Ago"), threeMonths.months.map { it.month })
        assertEquals(MetricsPeriod.THREE_MONTHS, threeMonths.selectedPeriod)
        assertEquals(calendar(2025, Calendar.SEPTEMBER, 1).timeInMillis, twelveMonthRange.first)
        assertEquals(calendar(2026, Calendar.SEPTEMBER, 1).timeInMillis, twelveMonthRange.second)
    }

    @Test
    fun negativeDatabaseValueIsNeverExposedAsExpense() {
        val reference = calendar(2026, Calendar.AUGUST, 15).timeInMillis

        val result = MetricsPeriodMapper.toMetricsData(
            totals = listOf(MonthlyExpenseTotal("2026-08", BigDecimal("-10.00"))),
            referenceMillis = reference
        )

        assertEquals(BigDecimal.ZERO, result.months.last().total)
        assertFalse(result.hasExpenses)
    }

    private fun calendar(year: Int, month: Int, day: Int): Calendar =
        Calendar.getInstance().apply {
            clear()
            set(year, month, day, 0, 0, 0)
        }
}
