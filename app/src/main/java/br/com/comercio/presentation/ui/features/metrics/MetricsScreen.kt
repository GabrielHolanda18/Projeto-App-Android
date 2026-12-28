package br.com.comercio.presentation.ui.features.metrics

import android.content.pm.ApplicationInfo
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.com.comercio.R
import br.com.comercio.presentation.theme.LocalPrivacyMode
import br.com.comercio.presentation.theme.comercioColors
import br.com.comercio.presentation.ui.common.ErrorView
import br.com.comercio.presentation.ui.common.LoadingView
import br.com.comercio.presentation.ui.common.UiState
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.random.Random

@Composable
fun MetricsScreen(
    uiState: UiState<MetricsData>,
    onPeriodSelected: (MetricsPeriod) -> Unit,
    onTabSelected: (MetricsTab) -> Unit = {},
    onSaveBudget: (category: String, monthlyLimitCents: Long) -> Unit = { _, _ -> },
    onDeleteBudget: (category: String) -> Unit = {}
) {
    when (uiState) {
        UiState.Loading -> LoadingView()
        is UiState.Error -> ErrorView(uiState.message)
        is UiState.Success -> MetricsContent(
            data = uiState.data,
            onPeriodSelected = onPeriodSelected,
            onTabSelected = onTabSelected,
            onSaveBudget = onSaveBudget,
            onDeleteBudget = onDeleteBudget
        )
    }
}

@Composable
private fun MetricsContent(
    data: MetricsData,
    onPeriodSelected: (MetricsPeriod) -> Unit,
    onTabSelected: (MetricsTab) -> Unit,
    onSaveBudget: (category: String, monthlyLimitCents: Long) -> Unit,
    onDeleteBudget: (category: String) -> Unit
) {
    val context = LocalContext.current
    val isDebugBuild = remember(context) {
        context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
    }
    var showSampleData by rememberSaveable { mutableStateOf(false) }
    var sampleSeed by rememberSaveable { mutableIntStateOf(1) }
    var isBudgetDialogOpen by remember { mutableStateOf(false) }
    var editingBudget by remember { mutableStateOf<CategoryBudgetProgress?>(null) }
    val isShowingSampleData = isDebugBuild && showSampleData

    val sampleExpenseBars = remember(data.months, sampleSeed) {
        buildSampleChartData(data.months, sampleSeed)
    }
    val effectiveData = remember(data, isShowingSampleData, sampleSeed, sampleExpenseBars) {
        if (isShowingSampleData) {
            buildSampleMetricsData(data, sampleExpenseBars, sampleSeed)
        } else {
            data
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .padding(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        MetricsSubTabBar(
            selectedTab = effectiveData.selectedTab,
            onTabSelected = onTabSelected
        )

        MetricsPeriodSelector(
            selectedPeriod = effectiveData.selectedPeriod,
            onPeriodSelected = onPeriodSelected
        )

        if (isDebugBuild) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = showSampleData,
                    onClick = { showSampleData = !showSampleData },
                    label = { Text(stringResource(R.string.metrics_sample_data)) }
                )
                if (showSampleData) {
                    TextButton(onClick = { sampleSeed++ }) {
                        Text(stringResource(R.string.metrics_sample_refresh))
                    }
                }
            }
            if (showSampleData) {
                Text(
                    text = stringResource(R.string.metrics_sample_caption),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        val openAddBudget: () -> Unit = {
            editingBudget = null
            isBudgetDialogOpen = true
        }
        val openEditBudget: (CategoryBudgetProgress) -> Unit = { budget ->
            editingBudget = budget
            isBudgetDialogOpen = true
        }

        when (effectiveData.selectedTab) {
            MetricsTab.FLOW -> CashFlowTabContent(
                data = effectiveData,
                onAddBudgetClick = openAddBudget,
                onEditBudgetClick = openEditBudget
            )
            MetricsTab.EXPENSES -> ExpensesTabContent(
                data = effectiveData,
                isShowingSampleData = isShowingSampleData,
                sampleBars = sampleExpenseBars,
                onAddBudgetClick = openAddBudget,
                onEditBudgetClick = openEditBudget
            )
            MetricsTab.INCOME -> IncomeTabContent(data = effectiveData)
        }
    }

    if (isBudgetDialogOpen) {
        BudgetEditDialog(
            editingBudget = editingBudget,
            availableCategories = data.availableBudgetCategories,
            onDismiss = {
                isBudgetDialogOpen = false
                editingBudget = null
            },
            onSave = onSaveBudget,
            onDelete = onDeleteBudget
        )
    }
}

@Composable
private fun MetricsSubTabBar(
    selectedTab: MetricsTab,
    onTabSelected: (MetricsTab) -> Unit
) {
    val semanticColors = MaterialTheme.comercioColors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, semanticColors.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            MetricsTab.entries.forEach { tab ->
                val isSelected = tab == selectedTab
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                Color.Transparent
                            }
                        )
                        .clickable(
                            role = Role.Tab,
                            onClick = { onTabSelected(tab) }
                        )
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricsPeriodSelector(
    selectedPeriod: MetricsPeriod,
    onPeriodSelected: (MetricsPeriod) -> Unit
) {
    val semanticColors = MaterialTheme.comercioColors
    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
        containerColor = MaterialTheme.colorScheme.surface,
        labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        MetricsPeriod.entries.forEach { period ->
            val isSelected = selectedPeriod == period
            FilterChip(
                selected = isSelected,
                onClick = { onPeriodSelected(period) },
                shape = RoundedCornerShape(12.dp),
                colors = chipColors,
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = isSelected,
                    borderColor = semanticColors.cardBorder,
                    selectedBorderColor = MaterialTheme.colorScheme.primary
                ),
                label = {
                    Text(
                        text = stringResource(
                            when (period) {
                                MetricsPeriod.THREE_MONTHS -> R.string.metrics_period_3
                                MetricsPeriod.SIX_MONTHS -> R.string.metrics_period_6
                                MetricsPeriod.TWELVE_MONTHS -> R.string.metrics_period_12
                            }
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun CashFlowTabContent(
    data: MetricsData,
    onAddBudgetClick: () -> Unit,
    onEditBudgetClick: (CategoryBudgetProgress) -> Unit
) {
    val semanticColors = MaterialTheme.comercioColors
    val privacyMode = LocalPrivacyMode.current

    // Summary Card: Entrada total vs Saída total vs Saldo líquido
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, semanticColors.cardBorder),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Saldo líquido (${data.selectedPeriod.monthCount}m)",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                SavingsRateBadge(
                    netBalance = data.netBalance,
                    totalIncome = data.totalIncome,
                    savingsRate = data.savingsRate
                )
            }

            val balanceColor = when {
                data.netBalance.signum() > 0 -> semanticColors.incomeText
                data.netBalance.signum() < 0 -> semanticColors.expenseText
                else -> MaterialTheme.colorScheme.onSurface
            }
            Text(
                text = formatDisplayMoney(data.netBalance, privacyMode),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = balanceColor
            )

            HorizontalDivider(color = semanticColors.cardBorder.copy(alpha = 0.65f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SummaryMetricColumn(
                    label = "Entradas",
                    value = formatDisplayMoney(data.totalIncome, privacyMode),
                    dotColor = semanticColors.income,
                    valueColor = semanticColors.incomeText,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(36.dp)
                        .background(semanticColors.cardBorder.copy(alpha = 0.7f))
                )
                SummaryMetricColumn(
                    label = "Saídas",
                    value = formatDisplayMoney(data.totalExpense, privacyMode),
                    dotColor = semanticColors.expense,
                    valueColor = semanticColors.expenseText,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 16.dp)
                )
            }
        }
    }

    // Cash Flow Sankey Card
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, semanticColors.cardBorder),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Fluxo de caixa",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Distribuição proporcional entre categorias de gasto e saldo livre",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (data.flowSegments.isEmpty()) {
                Text(
                    text = "Registre entradas e saídas para visualizar o fluxo de caixa do período.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                CashFlowSankeySection(
                    totalIncome = data.totalIncome,
                    totalExpense = data.totalExpense,
                    segments = data.flowSegments
                )
            }
        }
    }

    // Monthly Balance Line/Area Evolution Card
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, semanticColors.cardBorder),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Evolução do saldo mensal",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Resultado líquido (entradas − saídas) mês a mês",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            MonthlyBalanceAreaChart(data = data.cashFlowMonths)

            ChartLegendRow(
                dotColor = semanticColors.accentIndigo,
                label = stringResource(R.string.metrics_current_month)
            )
        }
    }

    BudgetSection(
        budgets = data.categoryBudgets,
        currentMonthLabel = data.currentMonthLabel,
        onAddClick = onAddBudgetClick,
        onEditClick = onEditBudgetClick
    )
}

@Composable
private fun ExpensesTabContent(
    data: MetricsData,
    isShowingSampleData: Boolean,
    sampleBars: List<MonthlyBarData>,
    onAddBudgetClick: () -> Unit,
    onEditBudgetClick: (CategoryBudgetProgress) -> Unit
) {
    val semanticColors = MaterialTheme.comercioColors
    val realBars = remember(data.months) {
        data.months.map { month ->
            MonthlyBarData(
                month = month.month,
                totalValue = month.total.toFloat(),
                valueLabel = formatCompactCurrency(month.total),
                isHighlighted = month.isCurrentMonth
            )
        }
    }
    val chartData = if (isShowingSampleData) sampleBars else realBars

    PeriodTotalSummaryCard(
        title = "Total em gastos (${data.selectedPeriod.monthCount}m)",
        total = data.totalExpense,
        monthCount = data.selectedPeriod.monthCount,
        accentColor = semanticColors.expenseText
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, semanticColors.cardBorder),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 12.dp, vertical = 18.dp)
                .padding(bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.metrics_chart_title),
                modifier = Modifier.padding(horizontal = 4.dp),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            MonthlyBarChart(
                data = chartData,
                highlightedColor = semanticColors.expense
            )
            ChartLegendRow(
                dotColor = semanticColors.expense,
                label = stringResource(R.string.metrics_current_month)
            )
        }
    }

    BudgetSection(
        budgets = data.categoryBudgets,
        currentMonthLabel = data.currentMonthLabel,
        onAddClick = onAddBudgetClick,
        onEditClick = onEditBudgetClick
    )

    CategoryRankingCard(
        title = "Ranking de categorias",
        subtitle = "Proporção de cada categoria no total de gastos",
        categories = data.expenseCategories,
        palette = ExpenseCategoryPalette,
        emptyMessage = stringResource(R.string.metrics_empty)
    )
}

@Composable
private fun IncomeTabContent(data: MetricsData) {
    val semanticColors = MaterialTheme.comercioColors
    val incomeBars = remember(data.incomeMonths) {
        data.incomeMonths.map { month ->
            MonthlyBarData(
                month = month.month,
                totalValue = month.total.toFloat(),
                valueLabel = formatCompactCurrency(month.total),
                isHighlighted = month.isCurrentMonth
            )
        }
    }

    PeriodTotalSummaryCard(
        title = "Total em entradas (${data.selectedPeriod.monthCount}m)",
        total = data.totalIncome,
        monthCount = data.selectedPeriod.monthCount,
        accentColor = semanticColors.incomeText
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, semanticColors.cardBorder),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 12.dp, vertical = 18.dp)
                .padding(bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Entradas mensais",
                modifier = Modifier.padding(horizontal = 4.dp),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            MonthlyBarChart(
                data = incomeBars,
                highlightedColor = semanticColors.income,
                barContentDescription = { bar -> "${bar.month}, entradas de ${bar.valueLabel}" }
            )
            ChartLegendRow(
                dotColor = semanticColors.income,
                label = stringResource(R.string.metrics_current_month)
            )
        }
    }

    CategoryRankingCard(
        title = "Entradas por categoria",
        subtitle = "Participação de cada origem de receita no período",
        categories = data.incomeCategories,
        palette = IncomeCategoryPalette,
        emptyMessage = "Suas entradas aparecerão aqui assim que houver receitas no período."
    )
}

@Composable
private fun PeriodTotalSummaryCard(
    title: String,
    total: BigDecimal,
    monthCount: Int,
    accentColor: Color
) {
    val semanticColors = MaterialTheme.comercioColors
    val privacyMode = LocalPrivacyMode.current
    val monthlyAverage = remember(total, monthCount) {
        if (monthCount > 0) {
            total.divide(BigDecimal.valueOf(monthCount.toLong()), 2, RoundingMode.HALF_UP)
        } else {
            BigDecimal.ZERO
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, semanticColors.cardBorder),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = formatDisplayMoney(total, privacyMode),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )
            }
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Média mensal",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = formatDisplayMoney(monthlyAverage, privacyMode),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun SavingsRateBadge(
    netBalance: BigDecimal,
    totalIncome: BigDecimal,
    savingsRate: Float?
) {
    val semanticColors = MaterialTheme.comercioColors
    val (label, containerColor, contentColor) = when {
        savingsRate != null && savingsRate >= 0f -> Triple(
            "Economia ${formatPercentageLabel(savingsRate)}",
            semanticColors.incomeContainer,
            semanticColors.onIncomeContainer
        )

        netBalance.signum() < 0 -> Triple(
            "Déficit",
            semanticColors.expenseContainer,
            semanticColors.onExpenseContainer
        )

        totalIncome.signum() == 0 -> Triple(
            "Sem movimento",
            semanticColors.subtleSurface,
            MaterialTheme.colorScheme.onSurfaceVariant
        )

        else -> Triple(
            "Equilibrado",
            semanticColors.subtleSurface,
            MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = containerColor
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = contentColor
        )
    }
}

@Composable
private fun SummaryMetricColumn(
    label: String,
    value: String,
    dotColor: Color,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ChartLegendRow(
    dotColor: Color,
    label: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = label,
            modifier = Modifier.padding(start = 8.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelMedium
        )
    }
}

private fun buildSampleMetricsData(
    realData: MetricsData,
    sampleExpenseBars: List<MonthlyBarData>,
    seed: Int
): MetricsData {
    val random = Random(seed * 97 + realData.months.size)
    val expenseMonths = realData.months.mapIndexed { index, month ->
        val barValue = sampleExpenseBars.getOrNull(index)?.totalValue?.toLong() ?: 0L
        month.copy(total = BigDecimal.valueOf(barValue))
    }
    val incomeMonths = realData.months.mapIndexed { index, month ->
        val expenseVal = expenseMonths[index].total.toInt()
        val delta = random.nextInt(from = -300, until = 1_400)
        val incomeVal = (expenseVal + delta).coerceAtLeast(450)
        month.copy(total = BigDecimal.valueOf(incomeVal.toLong()))
    }
    val cashFlowMonths = realData.months.mapIndexed { index, month ->
        val inc = incomeMonths[index].total
        val exp = expenseMonths[index].total
        MonthlyCashFlowData(
            periodKey = month.periodKey,
            month = month.month,
            income = inc,
            expense = exp,
            netBalance = inc - exp,
            isCurrentMonth = month.isCurrentMonth
        )
    }
    val totalIncome = incomeMonths.fold(BigDecimal.ZERO) { acc, m -> acc + m.total }
    val totalExpense = expenseMonths.fold(BigDecimal.ZERO) { acc, m -> acc + m.total }
    val netBalance = totalIncome - totalExpense
    val savingsRate = if (totalIncome.signum() > 0) {
        netBalance.multiply(BigDecimal("100"))
            .divide(totalIncome, 1, RoundingMode.HALF_UP)
            .toFloat()
    } else {
        null
    }

    val expenseSplits = listOf(
        "Moradia" to 0.34,
        "Alimentação" to 0.26,
        "Transporte" to 0.16,
        "Contas" to 0.14,
        "Entretenimento" to 0.10
    )
    val expenseCategories = buildSampleBreakdown(totalExpense, expenseSplits)
    val incomeSplits = listOf(
        "Vendas" to 0.62,
        "Serviços" to 0.25,
        "Rendimentos" to 0.13
    )
    val incomeCategories = buildSampleBreakdown(totalIncome, incomeSplits)

    val flowBase = totalIncome.max(totalExpense)
    val flowSegments = buildList {
        if (flowBase.signum() > 0) {
            expenseCategories.take(4).forEach { cat ->
                add(
                    CashFlowSegment(
                        label = cat.category,
                        amount = cat.total,
                        percentage = cat.total.multiply(BigDecimal("100"))
                            .divide(flowBase, 1, RoundingMode.HALF_UP)
                            .toFloat(),
                        isRemainingBalance = false
                    )
                )
            }
            val rest = expenseCategories.drop(4).fold(BigDecimal.ZERO) { acc, c -> acc + c.total }
            if (rest.signum() > 0) {
                add(
                    CashFlowSegment(
                        label = "Outros gastos",
                        amount = rest,
                        percentage = rest.multiply(BigDecimal("100"))
                            .divide(flowBase, 1, RoundingMode.HALF_UP)
                            .toFloat(),
                        isRemainingBalance = false
                    )
                )
            }
            if (netBalance.signum() > 0) {
                add(
                    CashFlowSegment(
                        label = "Saldo livre",
                        amount = netBalance,
                        percentage = netBalance.multiply(BigDecimal("100"))
                            .divide(flowBase, 1, RoundingMode.HALF_UP)
                            .toFloat(),
                        isRemainingBalance = true
                    )
                )
            }
        }
    }

    return realData.copy(
        months = expenseMonths,
        incomeMonths = incomeMonths,
        cashFlowMonths = cashFlowMonths,
        totalIncome = totalIncome,
        totalExpense = totalExpense,
        netBalance = netBalance,
        savingsRate = savingsRate,
        expenseCategories = expenseCategories,
        incomeCategories = incomeCategories,
        flowSegments = flowSegments
    )
}

private fun buildSampleBreakdown(
    total: BigDecimal,
    splits: List<Pair<String, Double>>
): List<CategoryBreakdownItem> {
    if (total.signum() <= 0) return emptyList()
    var allocated = BigDecimal.ZERO
    return splits.mapIndexed { index, (name, share) ->
        val amount = if (index == splits.lastIndex) {
            (total - allocated).max(BigDecimal.ZERO)
        } else {
            total.multiply(BigDecimal.valueOf(share)).setScale(2, RoundingMode.HALF_UP)
                .also { allocated += it }
        }
        val pct = amount.multiply(BigDecimal("100"))
            .divide(total, 1, RoundingMode.HALF_UP)
            .toFloat()
        CategoryBreakdownItem(
            category = name,
            total = amount,
            percentage = pct,
            transactionCount = (index + 2) * 2
        )
    }
}

internal fun buildSampleChartData(
    months: List<MonthlyExpenseData>,
    seed: Int
): List<MonthlyBarData> {
    val random = Random(seed * 31 + months.size)
    return months.mapIndexed { index, month ->
        val shouldBeZero = index % 4 == 1 && !month.isCurrentMonth
        val total = if (shouldBeZero) 0 else random.nextInt(from = 120, until = 2_501)
        MonthlyBarData(
            month = month.month,
            totalValue = total.toFloat(),
            valueLabel = formatCompactCurrency(BigDecimal.valueOf(total.toLong())),
            isHighlighted = month.isCurrentMonth
        )
    }
}
