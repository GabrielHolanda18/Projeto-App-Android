package br.com.comercio.presentation.ui.features.metrics

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SampleChartDataTest {

    @Test
    fun sampleDataIsStableAndNeverChangesRealMonthlyData() {
        val months = listOf(
            month("Jun"),
            month("Jul"),
            month("Ago", isCurrentMonth = true)
        )

        val first = buildSampleChartData(months, seed = 7)
        val second = buildSampleChartData(months, seed = 7)

        assertEquals(first, second)
        assertEquals(BigDecimal.ZERO, months.first().total)
        assertEquals(3, first.size)
        assertTrue(first.last().isHighlighted)
        assertFalse(first.dropLast(1).any { it.isHighlighted })
        assertTrue(first.last().totalValue > 0f)
    }

    private fun month(
        label: String,
        isCurrentMonth: Boolean = false
    ): MonthlyExpenseData = MonthlyExpenseData(
        periodKey = label,
        month = label,
        total = BigDecimal.ZERO,
        isCurrentMonth = isCurrentMonth
    )
}
