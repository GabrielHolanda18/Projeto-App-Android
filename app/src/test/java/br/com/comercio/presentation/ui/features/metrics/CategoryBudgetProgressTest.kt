package br.com.comercio.presentation.ui.features.metrics

import br.com.comercio.data.model.CategoryBudgetEntity
import br.com.comercio.data.model.TransactionEntity
import br.com.comercio.data.model.TransactionType
import br.com.comercio.domain.repository.CategoryBudgetRepository
import br.com.comercio.domain.repository.TransactionRepository
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import java.io.IOException
import java.math.BigDecimal
import java.util.Calendar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryBudgetProgressTest {

    @Test
    fun evaluatesThresholdsStrictlyAt80And100PercentBoundaries() {
        val limitCents = 10_000L // R$ 100,00

        assertEquals(BudgetStatus.OK, CategoryBudgetProgressMapper.evaluateStatus(0L, limitCents))
        assertEquals(BudgetStatus.OK, CategoryBudgetProgressMapper.evaluateStatus(7_999L, limitCents))
        assertEquals(BudgetStatus.WARNING, CategoryBudgetProgressMapper.evaluateStatus(8_000L, limitCents))
        assertEquals(BudgetStatus.WARNING, CategoryBudgetProgressMapper.evaluateStatus(9_999L, limitCents))
        assertEquals(BudgetStatus.EXCEEDED, CategoryBudgetProgressMapper.evaluateStatus(10_000L, limitCents))
        assertEquals(BudgetStatus.EXCEEDED, CategoryBudgetProgressMapper.evaluateStatus(13_500L, limitCents))
    }

    @Test
    fun percentageFormattingAgreesWithColorThresholdsAtBoundaries() {
        val limitCents = 10_000L

        val pct7999 = CategoryBudgetProgressMapper.computePercentage(7_999L, limitCents)
        val pct8000 = CategoryBudgetProgressMapper.computePercentage(8_000L, limitCents)
        val pct9999 = CategoryBudgetProgressMapper.computePercentage(9_999L, limitCents)
        val pct10000 = CategoryBudgetProgressMapper.computePercentage(10_000L, limitCents)
        val pct12550 = CategoryBudgetProgressMapper.computePercentage(12_550L, limitCents)

        assertEquals("79%", CategoryBudgetProgressMapper.formatBudgetPercentage(pct7999))
        assertEquals("80%", CategoryBudgetProgressMapper.formatBudgetPercentage(pct8000))
        assertEquals("99%", CategoryBudgetProgressMapper.formatBudgetPercentage(pct9999))
        assertEquals("100%", CategoryBudgetProgressMapper.formatBudgetPercentage(pct10000))
        assertEquals("125%", CategoryBudgetProgressMapper.formatBudgetPercentage(pct12550))
        assertEquals("0%", CategoryBudgetProgressMapper.formatBudgetPercentage(0f))
        assertEquals("5,5%", CategoryBudgetProgressMapper.formatBudgetPercentage(5.5f))
    }

    @Test
    fun aggregatesOnlyCurrentMonthExpensesIgnoringCaseAndIncome() {
        val reference = calendar(2026, Calendar.AUGUST, 15).timeInMillis
        val transactions = listOf(
            // Previous month expense -> ignored
            tx(TransactionType.EXPENSE, "400.00", "Alimentação", 2026, Calendar.JULY, 31),
            // Next month expense -> ignored
            tx(TransactionType.EXPENSE, "200.00", "Alimentação", 2026, Calendar.SEPTEMBER, 1),
            // Current month income with same category -> ignored
            tx(TransactionType.INCOME, "500.00", "Alimentação", 2026, Calendar.AUGUST, 5),
            // Current month expenses with different casing & whitespace -> summed
            tx(TransactionType.EXPENSE, "120.50", "Alimentação", 2026, Calendar.AUGUST, 2),
            tx(TransactionType.EXPENSE, "79.50", " alimentação ", 2026, Calendar.AUGUST, 10),
            tx(TransactionType.EXPENSE, "450.00", "Transporte", 2026, Calendar.AUGUST, 12)
        )

        val spentByKey = CategoryBudgetProgressMapper.currentMonthSpentCentsByCategory(
            transactions = transactions,
            referenceMillis = reference
        )

        assertEquals(20_000L, spentByKey["alimentação"])
        assertEquals(45_000L, spentByKey["transporte"])
        assertEquals(2, spentByKey.size)
    }

    @Test
    fun buildsProgressListSortedByUsageAndComputesRemainingAndExceeded() {
        val budgets = listOf(
            CategoryBudgetEntity("Lazer", monthlyLimitCents = 50_000L, updatedAt = 1L),
            CategoryBudgetEntity("Alimentação", monthlyLimitCents = 100_000L, updatedAt = 1L),
            CategoryBudgetEntity("Transporte", monthlyLimitCents = 40_000L, updatedAt = 1L),
            CategoryBudgetEntity("Saúde", monthlyLimitCents = 30_000L, updatedAt = 1L)
        )
        val spent = mapOf(
            "lazer" to 10_000L,        // 20% -> OK
            "alimentação" to 85_000L,  // 85% -> WARNING
            "transporte" to 48_000L    // 120% -> EXCEEDED
            // Saúde has 0 spent -> 0% -> OK
        )

        val result = CategoryBudgetProgressMapper.buildProgressList(budgets, spent)

        assertEquals(listOf("Transporte", "Alimentação", "Lazer", "Saúde"), result.map { it.category })

        val transporte = result[0]
        assertEquals(BudgetStatus.EXCEEDED, transporte.status)
        assertEquals(120.0f, transporte.percentage, 0.01f)
        assertEquals(1.0f, transporte.progressFraction, 0.001f)
        assertEquals(-8_000L, transporte.remainingCents)
        assertEquals(BigDecimal("80.00"), transporte.exceededAmount)

        val alimentacao = result[1]
        assertEquals(BudgetStatus.WARNING, alimentacao.status)
        assertEquals(85.0f, alimentacao.percentage, 0.01f)
        assertEquals(0.85f, alimentacao.progressFraction, 0.001f)
        assertEquals(BigDecimal("150.00"), alimentacao.remainingAmount)
        assertEquals(BigDecimal.ZERO, alimentacao.exceededAmount)

        val lazer = result[2]
        assertEquals(BudgetStatus.OK, lazer.status)
        assertEquals(BigDecimal("400.00"), lazer.remainingAmount)

        val saude = result[3]
        assertEquals(BudgetStatus.OK, saude.status)
        assertEquals(0L, saude.spentCents)
        assertEquals(0f, saude.progressFraction, 0.001f)
    }

    @Test
    fun parsesValidAndRejectsInvalidBudgetLimitInputs() {
        assertEquals(50_000L, CategoryBudgetProgressMapper.parseBudgetLimitToCents("500"))
        assertEquals(50_050L, CategoryBudgetProgressMapper.parseBudgetLimitToCents("500,50"))
        assertEquals(50_050L, CategoryBudgetProgressMapper.parseBudgetLimitToCents("500.50"))
        assertEquals(125_075L, CategoryBudgetProgressMapper.parseBudgetLimitToCents("1.250,75"))
        assertEquals(80_000L, CategoryBudgetProgressMapper.parseBudgetLimitToCents("R$ 800,00"))
        assertEquals(150_000L, CategoryBudgetProgressMapper.parseBudgetLimitToCents("1.500"))
        assertEquals(150_000L, CategoryBudgetProgressMapper.parseBudgetLimitToCents("R$ 1.500"))
        assertEquals(1_250_000L, CategoryBudgetProgressMapper.parseBudgetLimitToCents("12.500"))
        assertEquals(100_000_000L, CategoryBudgetProgressMapper.parseBudgetLimitToCents("1.000.000"))

        assertNull(CategoryBudgetProgressMapper.parseBudgetLimitToCents(""))
        assertNull(CategoryBudgetProgressMapper.parseBudgetLimitToCents("0"))
        assertNull(CategoryBudgetProgressMapper.parseBudgetLimitToCents("0,00"))
        assertNull(CategoryBudgetProgressMapper.parseBudgetLimitToCents("0.000"))
        assertNull(CategoryBudgetProgressMapper.parseBudgetLimitToCents("-100"))
        assertNull(CategoryBudgetProgressMapper.parseBudgetLimitToCents("-1.500"))
        assertNull(CategoryBudgetProgressMapper.parseBudgetLimitToCents("10,123"))
        assertNull(CategoryBudgetProgressMapper.parseBudgetLimitToCents("1.2345"))
        assertNull(CategoryBudgetProgressMapper.parseBudgetLimitToCents("abc"))

        assertEquals("800,00", CategoryBudgetProgressMapper.formatCentsForInput(80_000L))
        assertEquals("1250,75", CategoryBudgetProgressMapper.formatCentsForInput(125_075L))
    }

    @Test
    fun suggestsUnbudgetedCategoriesBeforeAlreadyBudgetedOnes() {
        val dbCategories = listOf("Mercado", "Alimentação", "assinaturas")
        val budgets = listOf(
            CategoryBudgetEntity("Alimentação", monthlyLimitCents = 80_000L, updatedAt = 1L)
        )

        val merged = CategoryBudgetProgressMapper.mergeSuggestedCategories(dbCategories, budgets)

        assertTrue(merged.indexOf("Mercado") < merged.indexOf("Alimentação"))
        assertTrue(merged.indexOf("assinaturas") < merged.indexOf("Alimentação"))
        assertEquals(1, merged.count { it.equals("Alimentação", ignoreCase = true) })
    }

    @Test
    fun formatsCurrentMonthLabelUsingCalendarWithoutJavaTime() {
        val reference = calendar(2026, Calendar.AUGUST, 15).timeInMillis
        assertEquals("Ago/2026", CategoryBudgetProgressMapper.currentMonthLabel(reference))
    }

    @Test(expected = IllegalArgumentException::class)
    fun categoryBudgetEntityRejectsNonPositiveLimit() {
        CategoryBudgetEntity("Alimentação", monthlyLimitCents = 0L, updatedAt = 1L)
    }

    @Test(expected = IllegalArgumentException::class)
    fun categoryBudgetEntityRejectsBlankCategory() {
        CategoryBudgetEntity("   ", monthlyLimitCents = 10_000L, updatedAt = 1L)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun saveAndDeleteBudgetPropagateFriendlyErrorsAndDoNotSwallowCancellation() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val transactionRepository = mockk<TransactionRepository>()
            every { transactionRepository.observeBetween(any(), any()) } returns emptyFlow()
            every { transactionRepository.observeCategories() } returns emptyFlow()

            val budgetRepository = mockk<CategoryBudgetRepository>()
            every { budgetRepository.observeAll() } returns emptyFlow()
            coEvery { budgetRepository.upsert("Alimentação", 100_000L, any()) } throws IOException("disk full")
            coEvery { budgetRepository.delete("Alimentação") } throws IllegalStateException("db error")

            val viewModel = MetricsViewModel(
                repository = transactionRepository,
                budgetRepository = budgetRepository
            )

            viewModel.saveBudget("Alimentação", 100_000L)
            advanceUntilIdle()
            assertEquals("Não foi possível acessar o armazenamento. Tente novamente.", viewModel.errorMessage.value)

            viewModel.clearError()
            assertNull(viewModel.errorMessage.value)

            viewModel.deleteBudget("Alimentação")
            advanceUntilIdle()
            assertEquals("Não foi possível remover a meta.", viewModel.errorMessage.value)

            viewModel.clearError()
            coEvery { budgetRepository.upsert("Transporte", 50_000L, any()) } throws CancellationException("cancelled")
            viewModel.saveBudget("Transporte", 50_000L)
            advanceUntilIdle()
            assertNull(viewModel.errorMessage.value)
        } finally {
            Dispatchers.resetMain()
        }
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
