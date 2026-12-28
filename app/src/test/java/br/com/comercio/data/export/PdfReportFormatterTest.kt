package br.com.comercio.data.export

import br.com.comercio.data.model.TransactionEntity
import br.com.comercio.data.model.TransactionType
import java.math.BigDecimal
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfReportFormatterTest {

    private val utc: TimeZone = TimeZone.getTimeZone("UTC")

    @Test
    fun buildsMonthlyTotalsFilteringOnlyCurrentMonth() {
        val referenceMillis = epochMillis(2026, Calendar.MAY, 15, 12, 0, 0)
        val mayStartBoundary = epochMillis(2026, Calendar.MAY, 1, 0, 0, 0, 0)
        val aprilEndBoundary = mayStartBoundary - 1L
        val juneStartBoundary = epochMillis(2026, Calendar.JUNE, 1, 0, 0, 0, 0)

        val transactions = listOf(
            TransactionEntity.create(
                type = TransactionType.INCOME,
                amount = BigDecimal("1500.50"),
                category = "Vendas",
                timestamp = epochMillis(2026, Calendar.MAY, 10, 9, 30, 0),
                description = "Balcão"
            ),
            TransactionEntity.create(
                type = TransactionType.INCOME,
                amount = BigDecimal("499.50"),
                category = "Serviços",
                timestamp = mayStartBoundary,
                description = "Abertura do mês"
            ),
            TransactionEntity.create(
                type = TransactionType.EXPENSE,
                amount = BigDecimal("300.00"),
                category = "Fornecedores",
                timestamp = epochMillis(2026, Calendar.MAY, 12, 16, 0, 0),
                description = "Compra semanal"
            ),
            TransactionEntity.create(
                type = TransactionType.EXPENSE,
                amount = BigDecimal("150.25"),
                category = "Energia",
                timestamp = epochMillis(2026, Calendar.MAY, 20, 14, 15, 0),
                description = "Conta de luz"
            ),
            TransactionEntity.create(
                type = TransactionType.INCOME,
                amount = BigDecimal("9999.00"),
                category = "Vendas",
                timestamp = aprilEndBoundary,
                description = "Mês anterior"
            ),
            TransactionEntity.create(
                type = TransactionType.EXPENSE,
                amount = BigDecimal("8888.00"),
                category = "Aluguel",
                timestamp = juneStartBoundary,
                description = "Próximo mês"
            )
        )

        val report = PdfReportFormatter.buildMonthlyReport(
            establishmentName = "  Padaria Central  ",
            transactions = transactions,
            referenceMillis = referenceMillis,
            timeZone = utc
        )

        assertEquals("Padaria Central", report.establishmentName)
        assertEquals("Maio de 2026", report.periodLabel)
        assertEquals(mayStartBoundary, report.monthStartMillis)
        assertEquals(juneStartBoundary, report.monthEndMillis)
        assertEquals(BigDecimal("2000.00"), report.totalIncome)
        assertEquals(BigDecimal("450.25"), report.totalExpense)
        assertEquals(BigDecimal("1549.75"), report.netBalance)
        assertEquals(4, report.transactions.size)
        assertEquals("20/05/2026", report.transactions.first().dateFormatted)
        assertEquals("01/05/2026", report.transactions.last().dateFormatted)
    }

    @Test
    fun ordersTopExpenseCategoriesDescendingAndComputesPercentages() {
        val referenceMillis = epochMillis(2026, Calendar.AUGUST, 10, 10, 0, 0)
        val transactions = listOf(
            TransactionEntity.create(
                type = TransactionType.INCOME,
                amount = BigDecimal("5000.00"),
                category = "Vendas",
                timestamp = epochMillis(2026, Calendar.AUGUST, 2, 10, 0, 0)
            ),
            TransactionEntity.create(
                type = TransactionType.EXPENSE,
                amount = BigDecimal("100.00"),
                category = "Energia",
                timestamp = epochMillis(2026, Calendar.AUGUST, 3, 10, 0, 0)
            ),
            TransactionEntity.create(
                type = TransactionType.EXPENSE,
                amount = BigDecimal("200.00"),
                category = "Fornecedores",
                timestamp = epochMillis(2026, Calendar.AUGUST, 8, 10, 0, 0)
            ),
            TransactionEntity.create(
                type = TransactionType.EXPENSE,
                amount = BigDecimal("100.00"),
                category = "fornecedores",
                timestamp = epochMillis(2026, Calendar.AUGUST, 4, 10, 0, 0)
            ),
            TransactionEntity.create(
                type = TransactionType.EXPENSE,
                amount = BigDecimal("600.00"),
                category = "Aluguel",
                timestamp = epochMillis(2026, Calendar.AUGUST, 5, 10, 0, 0)
            )
        )

        val report = PdfReportFormatter.buildMonthlyReport(
            establishmentName = "Loja Exemplo",
            transactions = transactions,
            referenceMillis = referenceMillis,
            timeZone = utc
        )

        assertEquals(BigDecimal("1000.00"), report.totalExpense)
        assertEquals(3, report.topExpenseCategories.size)

        assertEquals("Aluguel", report.topExpenseCategories[0].category)
        assertEquals(BigDecimal("600.00"), report.topExpenseCategories[0].total)
        assertEquals(60.0, report.topExpenseCategories[0].percentage, 0.001)
        assertEquals(1, report.topExpenseCategories[0].transactionCount)

        assertEquals("Fornecedores", report.topExpenseCategories[1].category)
        assertEquals(BigDecimal("300.00"), report.topExpenseCategories[1].total)
        assertEquals(30.0, report.topExpenseCategories[1].percentage, 0.001)
        assertEquals(2, report.topExpenseCategories[1].transactionCount)

        assertEquals("Energia", report.topExpenseCategories[2].category)
        assertEquals(BigDecimal("100.00"), report.topExpenseCategories[2].total)
        assertEquals(10.0, report.topExpenseCategories[2].percentage, 0.001)
        assertEquals(1, report.topExpenseCategories[2].transactionCount)
    }

    @Test
    fun limitsTopCategoriesAndBreaksTiesAlphabetically() {
        val referenceMillis = epochMillis(2026, Calendar.OCTOBER, 12, 12, 0, 0)
        val ts = epochMillis(2026, Calendar.OCTOBER, 5, 12, 0, 0)
        val transactions = listOf(
            TransactionEntity.create(TransactionType.EXPENSE, BigDecimal("50.00"), "Internet", ts),
            TransactionEntity.create(TransactionType.EXPENSE, BigDecimal("200.00"), "Zeladoria", ts),
            TransactionEntity.create(TransactionType.EXPENSE, BigDecimal("200.00"), "Aluguel", ts),
            TransactionEntity.create(TransactionType.EXPENSE, BigDecimal("300.00"), "Estoque", ts),
            TransactionEntity.create(TransactionType.EXPENSE, BigDecimal("150.00"), "Impostos", ts),
            TransactionEntity.create(TransactionType.EXPENSE, BigDecimal("100.00"), "Marketing", ts)
        )

        val report = PdfReportFormatter.buildMonthlyReport(
            establishmentName = "Comércio",
            transactions = transactions,
            referenceMillis = referenceMillis,
            timeZone = utc
        )

        assertEquals(BigDecimal("1000.00"), report.totalExpense)
        assertEquals(5, report.topExpenseCategories.size)
        assertEquals(
            listOf("Estoque", "Aluguel", "Zeladoria", "Impostos", "Marketing"),
            report.topExpenseCategories.map { it.category }
        )
        assertEquals(30.0, report.topExpenseCategories[0].percentage, 0.001)
        assertEquals(20.0, report.topExpenseCategories[1].percentage, 0.001)
        assertEquals(20.0, report.topExpenseCategories[2].percentage, 0.001)
        assertEquals(15.0, report.topExpenseCategories[3].percentage, 0.001)
        assertEquals(10.0, report.topExpenseCategories[4].percentage, 0.001)
    }

    @Test
    fun handlesEmptyMonthAndBlankEstablishmentName() {
        val referenceMillis = epochMillis(2026, Calendar.MARCH, 18, 8, 0, 0)
        val previousMonthOnly = listOf(
            TransactionEntity.create(
                type = TransactionType.EXPENSE,
                amount = BigDecimal("120.00"),
                category = "Água",
                timestamp = epochMillis(2026, Calendar.FEBRUARY, 28, 23, 59, 59)
            )
        )

        val report = PdfReportFormatter.buildMonthlyReport(
            establishmentName = "   ",
            transactions = previousMonthOnly,
            referenceMillis = referenceMillis,
            timeZone = utc
        )

        assertEquals(PdfReportFormatter.DEFAULT_ESTABLISHMENT_NAME, report.establishmentName)
        assertEquals("Março de 2026", report.periodLabel)
        assertEquals(BigDecimal("0.00"), report.totalIncome)
        assertEquals(BigDecimal("0.00"), report.totalExpense)
        assertEquals(BigDecimal("0.00"), report.netBalance)
        assertTrue(report.topExpenseCategories.isEmpty())
        assertTrue(report.transactions.isEmpty())
    }

    @Test
    fun computesNegativeNetBalanceAndRoundedPercentages() {
        val referenceMillis = epochMillis(2026, Calendar.JULY, 20, 12, 0, 0)
        val ts = epochMillis(2026, Calendar.JULY, 10, 12, 0, 0)
        val transactions = listOf(
            TransactionEntity.create(TransactionType.INCOME, BigDecimal("50.00"), "Vendas", ts),
            TransactionEntity.create(TransactionType.EXPENSE, BigDecimal("100.00"), "Cat A", ts),
            TransactionEntity.create(TransactionType.EXPENSE, BigDecimal("100.00"), "Cat B", ts),
            TransactionEntity.create(TransactionType.EXPENSE, BigDecimal("100.00"), "Cat C", ts)
        )

        val report = PdfReportFormatter.buildMonthlyReport(
            establishmentName = "Café",
            transactions = transactions,
            referenceMillis = referenceMillis,
            timeZone = utc
        )

        assertEquals(BigDecimal("50.00"), report.totalIncome)
        assertEquals(BigDecimal("300.00"), report.totalExpense)
        assertEquals(BigDecimal("-250.00"), report.netBalance)
        assertEquals(3, report.topExpenseCategories.size)
        report.topExpenseCategories.forEach { category ->
            assertEquals(33.3, category.percentage, 0.001)
        }
    }

    @Test
    fun decemberMonthBoundsRollsOverToNextYearJanuary() {
        val referenceMillis = epochMillis(2026, Calendar.DECEMBER, 28, 17, 51, 0)
        val (start, end) = PdfReportFormatter.currentMonthBounds(referenceMillis, utc)

        assertEquals(epochMillis(2026, Calendar.DECEMBER, 1, 0, 0, 0, 0), start)
        assertEquals(epochMillis(2027, Calendar.JANUARY, 1, 0, 0, 0, 0), end)
        assertEquals("Dezembro de 2026", PdfReportFormatter.formatPeriodLabel(referenceMillis, utc))
    }

    private fun epochMillis(
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        minute: Int,
        second: Int,
        millis: Int = 0
    ): Long = Calendar.getInstance(utc).apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, month)
        set(Calendar.DAY_OF_MONTH, day)
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
        set(Calendar.SECOND, second)
        set(Calendar.MILLISECOND, millis)
    }.timeInMillis
}
