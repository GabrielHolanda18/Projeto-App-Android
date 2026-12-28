package br.com.comercio.presentation.ui.features.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import br.com.comercio.data.local.database.dao.CategoryTotal
import br.com.comercio.presentation.theme.comercioColors
import br.com.comercio.presentation.ui.common.ErrorView
import br.com.comercio.presentation.ui.common.LoadingView
import br.com.comercio.presentation.ui.common.MonthPeriod
import br.com.comercio.presentation.ui.common.UiState
import java.math.BigDecimal
import java.math.RoundingMode

private val DonutColors = listOf(
    Color(0xFF22C55E),
    Color(0xFF38BDF8),
    Color(0xFFF59E0B),
    Color(0xFF818CF8),
    Color(0xFF2DD4BF),
    Color(0xFFFB923C),
    Color(0xFF94A3B8)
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
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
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
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, semanticColors.cardBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Ganhos vs Despesas",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                DonutChart(
                    modifier = Modifier.fillMaxWidth(),
                    net = data.projectedNet,
                    slices = chartSlices
                )
            }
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
