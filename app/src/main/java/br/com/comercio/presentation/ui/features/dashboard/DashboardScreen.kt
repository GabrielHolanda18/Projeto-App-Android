package br.com.comercio.presentation.ui.features.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import br.com.comercio.data.local.database.dao.CategoryTotal
import br.com.comercio.presentation.theme.comercioColors
import br.com.comercio.presentation.ui.common.ErrorView
import br.com.comercio.presentation.ui.common.LoadingView
import br.com.comercio.presentation.ui.common.MonthPeriod
import br.com.comercio.presentation.ui.common.UiState
import java.math.BigDecimal
import java.math.RoundingMode

private val MidnightTopGlow = Color(0xFF14183D)

private val ArcPalette = listOf(
    Color(0xFF7C6BFF),
    Color(0xFF38BDF8),
    Color(0xFF2DD4BF),
    Color(0xFFFBBF24),
    Color(0xFFFB7185),
    Color(0xFFA78BFA),
    Color(0xFFFB923C)
)

private const val MAX_ARC_LEGEND_ITEMS = 6

@Composable
fun DashboardScreen(
    uiState: UiState<DashboardData>,
    selectedIndex: Int,
    onPeriodSelected: (MonthPeriod) -> Unit,
    onIncomeClick: () -> Unit,
    onExpenseClick: () -> Unit
) {
    val backgroundColor = MaterialTheme.colorScheme.background
    val isDark = backgroundColor.luminance() < 0.5f
    val backgroundModifier = if (isDark) {
        Modifier.background(
            brush = Brush.verticalGradient(
                0.0f to MidnightTopGlow,
                0.4f to backgroundColor,
                1.0f to backgroundColor
            )
        )
    } else {
        Modifier.background(backgroundColor)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(backgroundModifier)
    ) {
        when (val state = uiState) {
            UiState.Loading -> LoadingView()
            is UiState.Error -> ErrorView(state.message)
            is UiState.Success -> DashboardContent(
                data = state.data,
                selectedIndex = selectedIndex,
                onPeriodSelected = onPeriodSelected,
                onIncomeClick = onIncomeClick,
                onExpenseClick = onExpenseClick
            )
        }
    }
}

@Composable
private fun DashboardContent(
    data: DashboardData,
    selectedIndex: Int,
    onPeriodSelected: (MonthPeriod) -> Unit,
    onIncomeClick: () -> Unit,
    onExpenseClick: () -> Unit
) {
    val semanticColors = MaterialTheme.comercioColors
    val hasExpenseCategories = data.slices.isNotEmpty()

    val arcItems = remember(
        data.slices,
        data.totalIncome,
        data.totalExpense,
        semanticColors.income,
        semanticColors.expense
    ) {
        buildSegmentedArcItems(
            slices = data.slices,
            totalIncome = data.totalIncome,
            totalExpense = data.totalExpense,
            incomeColor = semanticColors.income,
            expenseColor = semanticColors.expense
        )
    }

    val topExpenses = remember(data.slices) {
        data.slices.mapIndexed { index, slice ->
            CategoryTotal(slice.categoryKey, slice.value) to
                ArcPalette[index % ArcPalette.size]
        }
    }

    val centerLabel = if (hasExpenseCategories) "Total gasto" else "Saldo do mês"
    val centerAmount = if (hasExpenseCategories) data.totalExpense else data.projectedNet
    val centerAmountColor = when {
        hasExpenseCategories -> MaterialTheme.colorScheme.onSurface
        data.projectedNet.signum() < 0 -> semanticColors.expenseText
        else -> MaterialTheme.colorScheme.onSurface
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        PeriodTabRow(
            periods = MonthPeriod.entries.toList(),
            selectedIndex = selectedIndex,
            onPeriodSelected = onPeriodSelected
        )

        DonutChart(
            centerLabel = centerLabel,
            centerAmount = centerAmount,
            centerAmountColor = centerAmountColor,
            projectedNet = data.projectedNet,
            items = arcItems
        )

        SummaryCards(
            data = data,
            onIncomeClick = onIncomeClick,
            onExpenseClick = onExpenseClick
        )

        RecentTransactionsFeed(transactions = data.recentTransactions)

        TopExpensesList(categories = topExpenses)
    }
}

internal fun buildSegmentedArcItems(
    slices: List<DashboardSlice>,
    totalIncome: BigDecimal,
    totalExpense: BigDecimal,
    incomeColor: Color,
    expenseColor: Color
): List<SegmentedArcItem> {
    if (slices.isNotEmpty()) {
        if (slices.size <= MAX_ARC_LEGEND_ITEMS) {
            return slices.mapIndexed { index, slice ->
                SegmentedArcItem(
                    label = slice.categoryKey,
                    value = slice.value,
                    color = ArcPalette[index % ArcPalette.size],
                    fraction = slice.fraction
                )
            }
        }
        val visibleLimit = MAX_ARC_LEGEND_ITEMS - 1
        val leading = slices.take(visibleLimit)
        val remaining = slices.drop(visibleLimit)
        val otherValue = remaining.fold(BigDecimal.ZERO) { acc, item -> acc + item.value }
        val otherFraction = remaining.sumOf { it.fraction.toDouble() }.toFloat()

        return buildList(MAX_ARC_LEGEND_ITEMS) {
            leading.forEachIndexed { index, slice ->
                add(
                    SegmentedArcItem(
                        label = slice.categoryKey,
                        value = slice.value,
                        color = ArcPalette[index % ArcPalette.size],
                        fraction = slice.fraction
                    )
                )
            }
            if (otherValue.signum() > 0 && otherFraction > 0f) {
                add(
                    SegmentedArcItem(
                        label = "Outros",
                        value = otherValue,
                        color = ArcPalette[visibleLimit % ArcPalette.size],
                        fraction = otherFraction
                    )
                )
            }
        }
    }

    val totalFlow = totalIncome + totalExpense
    if (totalFlow.signum() <= 0) return emptyList()

    return buildList(2) {
        if (totalIncome.signum() > 0) {
            add(
                SegmentedArcItem(
                    label = "Entradas",
                    value = totalIncome,
                    color = incomeColor,
                    fraction = totalIncome.divide(totalFlow, 4, RoundingMode.HALF_UP).toFloat()
                )
            )
        }
        if (totalExpense.signum() > 0) {
            add(
                SegmentedArcItem(
                    label = "Saídas",
                    value = totalExpense,
                    color = expenseColor,
                    fraction = totalExpense.divide(totalFlow, 4, RoundingMode.HALF_UP).toFloat()
                )
            )
        }
    }
}
