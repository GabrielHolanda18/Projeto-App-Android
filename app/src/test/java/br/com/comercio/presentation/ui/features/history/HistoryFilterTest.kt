package br.com.comercio.presentation.ui.features.history

import br.com.comercio.data.model.TransactionEntity
import br.com.comercio.data.model.TransactionType
import br.com.comercio.domain.model.TransactionListItem
import br.com.comercio.domain.repository.RecurringTransactionRepository
import br.com.comercio.domain.repository.TransactionRepository
import br.com.comercio.presentation.ui.common.MonthPeriod
import br.com.comercio.presentation.ui.common.UiState
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.math.BigDecimal
import java.util.Calendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryFilterTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun dateRangeBoundsComputesSevenDaysThirtyDaysAndThisMonthWithCalendar() {
        val reference = calendarAt(year = 2026, month = Calendar.MARCH, day = 3, hour = 15, minute = 30)

        assertNull(HistoryDateRange.ALL.bounds(reference))

        val last7 = checkNotNull(HistoryDateRange.LAST_7_DAYS.bounds(reference))
        assertEquals(calendarAt(2026, Calendar.FEBRUARY, 25, 0, 0), last7.first)
        assertEquals(calendarAt(2026, Calendar.MARCH, 4, 0, 0), last7.second)

        val last30 = checkNotNull(HistoryDateRange.LAST_30_DAYS.bounds(reference))
        assertEquals(calendarAt(2026, Calendar.FEBRUARY, 2, 0, 0), last30.first)
        assertEquals(calendarAt(2026, Calendar.MARCH, 4, 0, 0), last30.second)

        val thisMonth = checkNotNull(HistoryDateRange.THIS_MONTH.bounds(reference))
        assertEquals(calendarAt(2026, Calendar.MARCH, 1, 0, 0), thisMonth.first)
        assertEquals(calendarAt(2026, Calendar.APRIL, 1, 0, 0), thisMonth.second)
    }

    @Test
    fun applyHistoryFiltersCombinesCategoryDateRangeTypeAndSearchQuery() {
        val reference = calendarAt(2026, Calendar.DECEMBER, 28, 17, 0)
        val rows = listOf(
            item(
                category = "Alimentação",
                description = "Almoço cliente",
                type = TransactionType.EXPENSE,
                timestamp = calendarAt(2026, Calendar.DECEMBER, 27, 12, 0)
            ),
            item(
                category = "Alimentação",
                description = "Almoço antigo",
                type = TransactionType.EXPENSE,
                timestamp = calendarAt(2026, Calendar.DECEMBER, 10, 12, 0)
            ),
            item(
                category = "Transporte",
                description = "Uber almoço",
                type = TransactionType.EXPENSE,
                timestamp = calendarAt(2026, Calendar.DECEMBER, 27, 13, 0)
            ),
            item(
                category = "Vendas",
                description = "Almoço evento",
                type = TransactionType.INCOME,
                timestamp = calendarAt(2026, Calendar.DECEMBER, 28, 10, 0),
                isProjected = true
            )
        )

        val filtered = applyHistoryFilters(
            rows = rows,
            searchQuery = "almoço",
            filter = HistoryFilter.EXPENSE,
            selectedCategory = "alimentação",
            dateRange = HistoryDateRange.LAST_7_DAYS,
            referenceMillis = reference
        )

        assertEquals(1, filtered.size)
        assertEquals("Almoço cliente", filtered.single().transaction.description)
    }

    @Test
    fun extractAvailableCategoriesDeduplicatesCaseInsensitivelyAndKeepsActiveSelection() {
        val rows = listOf(
            item("Transporte", "Uber", TransactionType.EXPENSE, 1_000L),
            item("alimentação", "Café", TransactionType.EXPENSE, 2_000L),
            item("Alimentação", "Almoço", TransactionType.EXPENSE, 3_000L)
        )

        val categories = extractAvailableCategories(rows, selectedCategory = "Mercado")

        assertEquals(listOf("alimentação", "Mercado", "Transporte"), categories)
    }

    @Test
    fun countActiveHistoryFiltersCountsAllActiveCriteria() {
        assertEquals(
            0,
            countActiveHistoryFilters("", HistoryFilter.ALL, null, HistoryDateRange.ALL)
        )
        assertEquals(
            2,
            countActiveHistoryFilters("mercado", HistoryFilter.ALL, "Alimentação", HistoryDateRange.ALL)
        )
        assertEquals(
            4,
            countActiveHistoryFilters(
                "mercado",
                HistoryFilter.EXPENSE,
                "Alimentação",
                HistoryDateRange.LAST_7_DAYS
            )
        )
    }

    @Test
    fun viewModelFiltersByCategoryAndDateRangeAndClearsAllFilters() = runTest {
        val reference = calendarAt(2026, Calendar.DECEMBER, 28, 17, 0)
        val repository = mockk<TransactionRepository>()
        val recurringRepository = mockk<RecurringTransactionRepository>()
        val recentMarket = item(
            category = "Mercado",
            description = "Compras semana",
            type = TransactionType.EXPENSE,
            timestamp = calendarAt(2026, Calendar.DECEMBER, 26, 10, 0)
        )
        val oldTransport = item(
            category = "Transporte",
            description = "Combustível",
            type = TransactionType.EXPENSE,
            timestamp = calendarAt(2026, Calendar.DECEMBER, 5, 9, 0)
        )

        every { repository.observeMonthRows(any(), any()) } returns flowOf(
            listOf(recentMarket, oldTransport)
        )
        every { repository.observeLatest(any()) } returns flowOf(
            listOf(recentMarket.transaction, oldTransport.transaction)
        )

        val viewModel = HistoryViewModel(
            repository = repository,
            recurringRepository = recurringRepository,
            referenceMillis = reference
        )

        val categories = viewModel.availableCategories.first { it.isNotEmpty() }
        assertEquals(listOf("Mercado", "Transporte"), categories)

        viewModel.selectCategory("Mercado")
        val byCategory = viewModel.uiState.first { state ->
            state is UiState.Success && state.data.values.flatten().size == 1
        } as UiState.Success
        assertEquals(
            listOf("Mercado"),
            byCategory.data.values.flatten().map { it.transaction.category }
        )

        // Selecting the same category toggles it off
        viewModel.selectCategory("Mercado")
        assertNull(viewModel.selectedCategory.value)

        // Selecting 7 days queries the 7-day bounds and filters out older items
        val expected7Days = checkNotNull(HistoryDateRange.LAST_7_DAYS.bounds(reference))
        viewModel.selectDateRange(HistoryDateRange.LAST_7_DAYS)
        val byLast7Days = viewModel.uiState.first { state ->
            state is UiState.Success && state.data.values.flatten().size == 1
        } as UiState.Success
        assertEquals(
            listOf(recentMarket.transaction.id),
            byLast7Days.data.values.flatten().map { it.transaction.id }
        )
        verify { repository.observeMonthRows(expected7Days.first, expected7Days.second) }

        // Selecting a MonthPeriod resets quick date range to ALL
        viewModel.selectPeriod(MonthPeriod.GERAL)
        assertEquals(HistoryDateRange.ALL, viewModel.selectedDateRange.value)
        assertEquals(MonthPeriod.GERAL, viewModel.selectedPeriod.value)

        // Clear filters resets all criteria
        viewModel.onSearchQueryChanged("compras")
        viewModel.selectFilter(HistoryFilter.EXPENSE)
        viewModel.selectCategory("Mercado")
        viewModel.selectDateRange(HistoryDateRange.LAST_30_DAYS)
        assertFalse(viewModel.canLoadMore.value)

        viewModel.clearFilters()
        assertEquals("", viewModel.searchQuery.value)
        assertEquals(HistoryFilter.ALL, viewModel.selectedFilter.value)
        assertNull(viewModel.selectedCategory.value)
        assertEquals(HistoryDateRange.ALL, viewModel.selectedDateRange.value)
        assertTrue(viewModel.uiState.first { it is UiState.Success } is UiState.Success)
    }

    private fun item(
        category: String,
        description: String,
        type: TransactionType,
        timestamp: Long,
        isProjected: Boolean = false
    ): TransactionListItem = TransactionListItem(
        transaction = TransactionEntity.create(
            type = type,
            amount = BigDecimal("50.00"),
            category = category,
            timestamp = timestamp,
            description = description
        ),
        isProjected = isProjected
    )

    private fun calendarAt(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        Calendar.getInstance().apply {
            clear()
            set(year, month, day, hour, minute, 0)
        }.timeInMillis
}
