package br.com.comercio.presentation.ui.features.metrics

import br.com.comercio.data.model.TransactionEntity
import br.com.comercio.data.model.TransactionType
import java.math.BigDecimal
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MetricsAnalyticsMapperTest {

    @Test
    fun aggregatesIncomeExpenseNetBalanceAndSavingsRateWithinPeriod() {
        val reference = calendar(2026, Calendar.AUGUST, 15).timeInMillis
        val transactions = listOf(
            // Outside 3-month window (Jun-Aug): should be ignored
            tx(TransactionType.INCOME, "9000.00", "Salário", 2026, Calendar.MAY, 20),
            tx(TransactionType.EXPENSE, "4000.00", "Aluguel", 2026, Calendar.MAY, 21),
            // Inside 3-month window (Jun, Jul, Ago)
            tx(TransactionType.INCOME, "5000.00", "Vendas", 2026, Calendar.JUNE, 10),
            tx(TransactionType.EXPENSE, "2000.00", "Moradia", 2026, Calendar.JUNE, 12),
            tx(TransactionType.INCOME, "3000.00", "Vendas", 2026, Calendar.AUGUST, 5),
            tx(TransactionType.EXPENSE, "1000.00", "Alimentação", 2026, Calendar.AUGUST, 8),
            tx(TransactionType.EXPENSE, "1000.00", "alimentação", 2026, Calendar.AUGUST, 9)
        )

        val result = MetricsPeriodMapper.fromTransactions(
            transactions = transactions,
            referenceMillis = reference,
            period = MetricsPeriod.THREE_MONTHS
        )

        assertEquals(listOf("Jun", "Jul", "Ago"), result.months.map { it.month })
        assertEquals(BigDecimal("8000.00"), result.totalIncome)
        assertEquals(BigDecimal("4000.00"), result.totalExpense)
        assertEquals(BigDecimal("4000.00"), result.netBalance)
        assertEquals(50.0f, result.savingsRate!!, 0.001f)
        assertTrue(result.hasExpenses)
        assertTrue(result.hasIncome)
        assertTrue(result.hasAnyData)

        // Monthly cash flow breakdown
        assertEquals(BigDecimal("3000.00"), result.cashFlowMonths[0].netBalance)
        assertEquals(BigDecimal.ZERO, result.cashFlowMonths[1].netBalance)
        assertEquals(BigDecimal("1000.00"), result.cashFlowMonths[2].netBalance)
        assertTrue(result.cashFlowMonths[2].isCurrentMonth)

        // Case-insensitive category merge + descending sort
        assertEquals(2, result.expenseCategories.size)
        assertEquals("Alimentação", result.expenseCategories[0].category)
        assertEquals(BigDecimal("2000.00"), result.expenseCategories[0].total)
        assertEquals(2, result.expenseCategories[0].transactionCount)
        assertEquals(50.0f, result.expenseCategories[0].percentage, 0.001f)
        assertEquals("Moradia", result.expenseCategories[1].category)

        // Income category breakdown
        assertEquals(1, result.incomeCategories.size)
        assertEquals("Vendas", result.incomeCategories[0].category)
        assertEquals(100.0f, result.incomeCategories[0].percentage, 0.001f)

        // Sankey segments: 2 expense categories + Saldo livre
        assertEquals(3, result.flowSegments.size)
        assertEquals("Saldo livre", result.flowSegments.last().label)
        assertTrue(result.flowSegments.last().isRemainingBalance)
        assertEquals(50.0f, result.flowSegments.last().percentage, 0.001f)
    }

    @Test
    fun groupsOverflowCategoriesIntoOutrosGastosAndOmitsSaldoLivreOnDeficit() {
        val reference = calendar(2026, Calendar.AUGUST, 15).timeInMillis
        val transactions = listOf(
            tx(TransactionType.INCOME, "1000.00", "Vendas", 2026, Calendar.AUGUST, 1),
            tx(TransactionType.EXPENSE, "500.00", "Moradia", 2026, Calendar.AUGUST, 2),
            tx(TransactionType.EXPENSE, "400.00", "Alimentação", 2026, Calendar.AUGUST, 3),
            tx(TransactionType.EXPENSE, "300.00", "Transporte", 2026, Calendar.AUGUST, 4),
            tx(TransactionType.EXPENSE, "200.00", "Contas", 2026, Calendar.AUGUST, 5),
            tx(TransactionType.EXPENSE, "100.00", "Lazer", 2026, Calendar.AUGUST, 6),
            tx(TransactionType.EXPENSE, "100.00", "Saúde", 2026, Calendar.AUGUST, 7)
        )

        val result = MetricsPeriodMapper.fromTransactions(
            transactions = transactions,
            referenceMillis = reference,
            period = MetricsPeriod.THREE_MONTHS
        )

        assertEquals(BigDecimal("-600.00"), result.netBalance)
        assertEquals(5, result.flowSegments.size)
        assertEquals("Outros gastos", result.flowSegments.last().label)
        assertEquals(BigDecimal("200.00"), result.flowSegments.last().amount)
        assertFalse(result.flowSegments.any { it.isRemainingBalance })
    }

    @Test
    fun emptyTransactionsProduceEmptyBreakdownsAndNullSavingsRate() {
        val reference = calendar(2026, Calendar.AUGUST, 15).timeInMillis

        val result = MetricsPeriodMapper.fromTransactions(
            transactions = emptyList(),
            referenceMillis = reference,
            period = MetricsPeriod.SIX_MONTHS
        )

        assertFalse(result.hasAnyData)
        assertNull(result.savingsRate)
        assertTrue(result.expenseCategories.isEmpty())
        assertTrue(result.incomeCategories.isEmpty())
        assertTrue(result.flowSegments.isEmpty())
        assertEquals(6, result.cashFlowMonths.size)
    }

    @Test
    fun formatsSignedCompactCurrencyForPositiveNegativeAndZero() {
        assertEquals("R$0", formatSignedCompactCurrency(BigDecimal.ZERO))
        assertEquals("R$1,2k", formatSignedCompactCurrency(BigDecimal("1200.00")))
        assertEquals("-R$450", formatSignedCompactCurrency(BigDecimal("-450.00")))
        assertEquals("-R$2,5k", formatSignedCompactCurrency(BigDecimal("-2500.00")))
    }

    private fun tx(
        type: TransactionType,
        amount: String,
        category: String,
        year: Int,
        month: Int,
        day: Int
    ): TransactionEntity = TransactionEntity.create(
        type = type,
        amount = BigDecimal(amount),
        category = category,
        timestamp = calendar(year, month, day).timeInMillis
    )

    private fun calendar(year: Int, month: Int, day: Int): Calendar =
        Calendar.getInstance().apply {
            clear()
            set(year, month, day, 12, 0, 0)
        }
}
