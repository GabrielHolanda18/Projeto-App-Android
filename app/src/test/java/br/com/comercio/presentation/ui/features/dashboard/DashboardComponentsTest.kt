package br.com.comercio.presentation.ui.features.dashboard

import androidx.compose.ui.graphics.Color
import br.com.comercio.data.model.TransactionEntity
import br.com.comercio.data.model.TransactionType
import br.com.comercio.domain.model.TransactionListItem
import br.com.comercio.domain.repository.TransactionRepository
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardComponentsTest {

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
    fun allocateArcBlocksAlwaysSumsTo24AndKeepsPositiveSlicesVisible() {
        val blocks = allocateArcBlocks(
            fractions = listOf(0.55f, 0.25f, 0.15f, 0.05f),
            totalBlocks = SEGMENT_ARC_BLOCK_COUNT
        )

        assertEquals(4, blocks.size)
        assertEquals(SEGMENT_ARC_BLOCK_COUNT, blocks.sum())
        assertTrue(blocks.all { it >= 1 })
        assertTrue(blocks[0] > blocks[1])
        assertTrue(blocks[1] > blocks[2])
    }

    @Test
    fun allocateArcBlocksReturnsEmptyOrZerosWhenNoPositiveFractionExists() {
        assertTrue(allocateArcBlocks(emptyList()).isEmpty())
        assertEquals(listOf(0, 0), allocateArcBlocks(listOf(0f, -0.2f)))
    }

    @Test
    fun buildSegmentedArcItemsGroupsOverflowCategoriesIntoOutros() {
        val slices = (1..8).map { idx ->
            DashboardSlice(
                categoryKey = "Cat $idx",
                value = BigDecimal("100.00"),
                fraction = 0.125f
            )
        }

        val items = buildSegmentedArcItems(
            slices = slices,
            totalIncome = BigDecimal("1000.00"),
            totalExpense = BigDecimal("800.00"),
            incomeColor = Color.Green,
            expenseColor = Color.Red
        )

        assertEquals(6, items.size)
        assertEquals("Outros", items.last().label)
        assertEquals(BigDecimal("300.00"), items.last().value)
    }

    @Test
    fun buildSegmentedArcItemsFallsBackToIncomeVsExpenseWhenNoCategories() {
        val items = buildSegmentedArcItems(
            slices = emptyList(),
            totalIncome = BigDecimal("600.00"),
            totalExpense = BigDecimal("400.00"),
            incomeColor = Color.Green,
            expenseColor = Color.Red
        )

        assertEquals(2, items.size)
        assertEquals("Entradas", items[0].label)
        assertEquals("Saídas", items[1].label)
        assertEquals(Color.Green, items[0].color)
        assertEquals(Color.Red, items[1].color)
    }

    @Test
    fun formatRecentTimestampFormatsTodayYesterdayAndOlderDates() {
        val reference = calendarAt(year = 2026, month = Calendar.DECEMBER, day = 28, hour = 18, minute = 0)
        val sameDay = calendarAt(year = 2026, month = Calendar.DECEMBER, day = 28, hour = 9, minute = 45)
        val yesterday = calendarAt(year = 2026, month = Calendar.DECEMBER, day = 27, hour = 21, minute = 5)
        val older = calendarAt(year = 2026, month = Calendar.DECEMBER, day = 15, hour = 14, minute = 30)

        assertEquals("09:45", formatRecentTimestamp(sameDay, reference))
        assertEquals("Ontem · 21:05", formatRecentTimestamp(yesterday, reference))
        assertEquals("15/12 · 14:30", formatRecentTimestamp(older, reference))
    }

    @Test
    fun dashboardViewModelLimitsRecentTransactionsToLatestFiveAndSortsSlices() = runTest {
        val repository = mockk<TransactionRepository>()
        val allTransactions = (1..7).map { index ->
            TransactionEntity.create(
                type = if (index % 2 == 0) TransactionType.INCOME else TransactionType.EXPENSE,
                amount = BigDecimal(index * 10).setScale(2),
                category = "Cat $index",
                timestamp = index * 1_000L,
                description = "Lancamento $index"
            )
        }
        val monthRows = listOf(
            TransactionListItem(
                transaction = TransactionEntity.create(
                    type = TransactionType.EXPENSE,
                    amount = BigDecimal("50.00"),
                    category = "Transporte",
                    timestamp = 1_000L
                ),
                isProjected = false
            ),
            TransactionListItem(
                transaction = TransactionEntity.create(
                    type = TransactionType.EXPENSE,
                    amount = BigDecimal("200.00"),
                    category = "Alimentação",
                    timestamp = 2_000L
                ),
                isProjected = false
            )
        )

        val recentTransactions = allTransactions
            .sortedByDescending { it.timestamp }
            .take(DashboardViewModel.RECENT_TRANSACTIONS_LIMIT)

        every {
            repository.observeRecent(DashboardViewModel.RECENT_TRANSACTIONS_LIMIT)
        } returns flowOf(recentTransactions)
        every { repository.observeMonthRows(any(), any()) } returns flowOf(monthRows)

        val viewModel = DashboardViewModel(repository)
        val success = viewModel.uiState.first { it is UiState.Success } as UiState.Success

        assertEquals(5, success.data.recentTransactions.size)
        assertEquals(
            listOf(7_000L, 6_000L, 5_000L, 4_000L, 3_000L),
            success.data.recentTransactions.map { it.timestamp }
        )
        assertEquals(
            listOf("Alimentação", "Transporte"),
            success.data.slices.map { it.categoryKey }
        )
        verify(exactly = 1) {
            repository.observeRecent(DashboardViewModel.RECENT_TRANSACTIONS_LIMIT)
        }
        verify(exactly = 0) { repository.observeAll() }
    }

    private fun calendarAt(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
}
