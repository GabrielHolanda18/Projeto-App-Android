package br.com.comercio.presentation.ui.features.metrics

import android.content.pm.ApplicationInfo
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.com.comercio.R
import br.com.comercio.presentation.theme.comercioColors
import br.com.comercio.presentation.ui.common.ErrorView
import br.com.comercio.presentation.ui.common.LoadingView
import br.com.comercio.presentation.ui.common.UiState
import java.math.BigDecimal
import kotlin.random.Random

@Composable
fun MetricsScreen(
    uiState: UiState<MetricsData>,
    onPeriodSelected: (MetricsPeriod) -> Unit
) {
    when (uiState) {
        UiState.Loading -> LoadingView()
        is UiState.Error -> ErrorView(uiState.message)
        is UiState.Success -> MetricsContent(uiState.data, onPeriodSelected)
    }
}

@Composable
private fun MetricsContent(
    data: MetricsData,
    onPeriodSelected: (MetricsPeriod) -> Unit
) {
    val expenseColor = MaterialTheme.comercioColors.expense
    val context = LocalContext.current
    val isDebugBuild = remember(context) {
        context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
    }
    var showSampleData by rememberSaveable { mutableStateOf(false) }
    var sampleSeed by rememberSaveable { mutableIntStateOf(1) }
    val realChartData = remember(data.months) {
        data.months.map { month ->
            MonthlyBarData(
                month = month.month,
                totalValue = month.total.toFloat(),
                valueLabel = formatCompactCurrency(month.total),
                isHighlighted = month.isCurrentMonth
            )
        }
    }
    val sampleChartData = remember(data.months, sampleSeed) {
        buildSampleChartData(data.months, sampleSeed)
    }
    val isShowingSampleData = isDebugBuild && showSampleData
    val chartData = if (isShowingSampleData) {
        sampleChartData
    } else {
        realChartData
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = pluralStringResource(
                R.plurals.metrics_title,
                data.selectedPeriod.monthCount,
                data.selectedPeriod.monthCount
            ),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = stringResource(R.string.metrics_description),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium
        )
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.metrics_period_label),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val chipColors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    containerColor = MaterialTheme.colorScheme.surface,
                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val chipBorder = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = false,
                    borderColor = MaterialTheme.comercioColors.cardBorder,
                    selectedBorderColor = MaterialTheme.colorScheme.primary
                )
                MetricsPeriod.entries.forEach { period ->
                    val isSelected = data.selectedPeriod == period
                    FilterChip(
                        selected = isSelected,
                        onClick = { onPeriodSelected(period) },
                        shape = RoundedCornerShape(12.dp),
                        colors = chipColors,
                        border = if (isSelected) {
                            FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = true,
                                selectedBorderColor = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            chipBorder
                        },
                        label = {
                            Text(
                                text = stringResource(
                                    when (period) {
                                        MetricsPeriod.THREE_MONTHS -> R.string.metrics_period_3
                                        MetricsPeriod.SIX_MONTHS -> R.string.metrics_period_6
                                        MetricsPeriod.TWELVE_MONTHS -> R.string.metrics_period_12
                                    }
                                )
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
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
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, MaterialTheme.comercioColors.cardBorder),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 20.dp)
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = stringResource(R.string.metrics_chart_title),
                    modifier = Modifier.padding(horizontal = 4.dp),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                MonthlyBarChart(data = chartData)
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
                            .background(expenseColor)
                    )
                    Text(
                        text = stringResource(R.string.metrics_current_month),
                        modifier = Modifier.padding(start = 8.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
        if (!data.hasExpenses && !isShowingSampleData) {
            Text(
                text = stringResource(R.string.metrics_empty),
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium
            )
        }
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
