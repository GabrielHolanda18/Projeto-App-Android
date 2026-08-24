package br.com.comercio.presentation.ui.features.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.com.comercio.data.local.database.dao.CategoryTotal
import br.com.comercio.presentation.ui.common.ErrorView
import br.com.comercio.presentation.ui.common.LoadingView
import br.com.comercio.presentation.ui.common.MonthPeriod
import br.com.comercio.presentation.theme.comercioColors
import br.com.comercio.presentation.ui.common.UiState
import java.math.BigDecimal
import java.math.RoundingMode

private val DonutColors = listOf(
    Color(0xFF16A34A),
    Color(0xFF0EA5E9),
    Color(0xFFF59E0B),
    Color(0xFF2563EB),
    Color(0xFF14B8A6),
    Color(0xFFF97316),
    Color(0xFF64748B)
)

@Composable
fun DashboardScreen(
    uiState: UiState<DashboardData>,
    selectedIndex: Int,
    onPeriodSelected: (MonthPeriod) -> Unit,
    onIncomeClick: () -> Unit,
    onExpenseClick: () -> Unit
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

@Composable
private fun DashboardContent(
    data: DashboardData,
    selectedIndex: Int,
    onPeriodSelected: (MonthPeriod) -> Unit,
    onIncomeClick: () -> Unit,
    onExpenseClick: () -> Unit
) {
    val semanticColors = MaterialTheme.comercioColors
    val chartSlices = remember(
        data.totalIncome,
        data.totalExpense,
        semanticColors.income,
        semanticColors.expense
    ) {
        reachSlices(
            income = data.totalIncome,
            expense = data.totalExpense,
            incomeColor = semanticColors.income,
            expenseColor = semanticColors.expense
        )
    }
    val topExpenses = remember(data.slices) {
        data.slices.mapIndexed { index, slice ->
            CategoryTotal(slice.categoryKey, slice.value) to
                DonutColors[index % DonutColors.size]
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Text(
            text = "Fluxo de Caixa",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        PeriodTabRow(
            periods = MonthPeriod.values().toList(),
            selectedIndex = selectedIndex,
            onPeriodSelected = onPeriodSelected
        )
        SummaryCards(
            data = data,
            onIncomeClick = onIncomeClick,
            onExpenseClick = onExpenseClick
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            DonutChart(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                net = data.projectedNet,
                slices = chartSlices
            )
        }
        TopExpensesList(categories = topExpenses)
    }
}

private fun reachSlices(
    income: BigDecimal,
    expense: BigDecimal,
    incomeColor: Color,
    expenseColor: Color
): List<Pair<Color, Float>> {
    val total = income + expense
    if (total.signum() == 0) return emptyList()
    return listOf(
        incomeColor to income.divide(total, 4, RoundingMode.HALF_UP).toFloat(),
        expenseColor to expense.divide(total, 4, RoundingMode.HALF_UP).toFloat()
    )
}
