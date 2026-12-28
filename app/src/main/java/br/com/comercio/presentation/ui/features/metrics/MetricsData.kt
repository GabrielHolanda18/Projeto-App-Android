package br.com.comercio.presentation.ui.features.metrics

import androidx.compose.runtime.Immutable
import java.math.BigDecimal

enum class MetricsPeriod(val monthCount: Int) {
    THREE_MONTHS(3),
    SIX_MONTHS(6),
    TWELVE_MONTHS(12)
}

@Immutable
data class MonthlyExpenseData(
    val periodKey: String,
    val month: String,
    val total: BigDecimal,
    val isCurrentMonth: Boolean
)

data class MetricsData(
    val months: List<MonthlyExpenseData>,
    val selectedPeriod: MetricsPeriod
) {
    val hasExpenses: Boolean
        get() = months.any { it.total.signum() > 0 }
}
