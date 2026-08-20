package br.com.comercio.presentation.ui.features.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import br.com.comercio.data.local.database.dao.CategoryTotal
import br.com.comercio.presentation.ui.common.ErrorView
import br.com.comercio.presentation.ui.common.LoadingView
import br.com.comercio.presentation.ui.common.MonthPeriod
import br.com.comercio.presentation.theme.Expense
import br.com.comercio.presentation.theme.Income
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
    onPeriodSelected: (MonthPeriod) -> Unit
) {
    when (val state = uiState) {
        UiState.Loading -> LoadingView()
        is UiState.Error -> ErrorView(state.message)
        is UiState.Success -> DashboardContent(
            data = state.data,
            selectedIndex = selectedIndex,
            onPeriodSelected = onPeriodSelected
        )
    }
}

@Composable
private fun DashboardContent(
    data: DashboardData,
    selectedIndex: Int,
    onPeriodSelected: (MonthPeriod) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Fluxo de Caixa",
            style = MaterialTheme.typography.headlineSmall
        )
        PeriodTabRow(
            periods = MonthPeriod.values().toList(),
            selectedIndex = selectedIndex,
            onPeriodSelected = onPeriodSelected
        )
        SummaryCards(income = data.income, expense = data.expense)
        DonutChart(net = data.net, slices = reachSlices(data.income, data.expense))
        CategoryLegend(
            categories = data.slices.mapIndexed { index, slice ->
                slice.categoryKey to DonutColors[index % DonutColors.size]
            }
        )
        TopExpensesList(
            categories = data.slices.map { CategoryTotal(it.categoryKey, it.value) }
        )
    }
}

private fun reachSlices(
    income: BigDecimal,
    expense: BigDecimal
): List<Pair<Color, Float>> {
    val total = income + expense
    if (total.signum() == 0) return emptyList()
    return listOf(
        Income to income.divide(total, 4, RoundingMode.HALF_UP).toFloat(),
        Expense to expense.divide(total, 4, RoundingMode.HALF_UP).toFloat()
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryLegend(
    categories: List<Pair<String, Color>>
) {
    FlowRow(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        categories.forEach { (label, color) ->
            Surface(
                color = color.copy(alpha = 0.16f),
                contentColor = color,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}