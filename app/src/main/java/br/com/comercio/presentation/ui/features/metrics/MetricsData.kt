package br.com.comercio.presentation.ui.features.metrics

import androidx.compose.runtime.Immutable
import java.math.BigDecimal

enum class MetricsTab(val label: String) {
    FLOW("Fluxo"),
    EXPENSES("Gastos"),
    INCOME("Entradas")
}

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

@Immutable
data class MonthlyCashFlowData(
    val periodKey: String,
    val month: String,
    val income: BigDecimal,
    val expense: BigDecimal,
    val netBalance: BigDecimal,
    val isCurrentMonth: Boolean
)

@Immutable
data class CategoryBreakdownItem(
    val category: String,
    val total: BigDecimal,
    val percentage: Float,
    val transactionCount: Int
)

@Immutable
data class CashFlowSegment(
    val label: String,
    val amount: BigDecimal,
    val percentage: Float,
    val isRemainingBalance: Boolean = false
)

enum class BudgetStatus {
    OK,
    WARNING,
    EXCEEDED
}

@Immutable
data class CategoryBudgetProgress(
    val category: String,
    val spentCents: Long,
    val limitCents: Long,
    val remainingCents: Long,
    val percentage: Float,
    val progressFraction: Float,
    val status: BudgetStatus
) {
    val spentAmount: BigDecimal
        get() = BigDecimal.valueOf(spentCents, 2)

    val limitAmount: BigDecimal
        get() = BigDecimal.valueOf(limitCents, 2)

    val remainingAmount: BigDecimal
        get() = BigDecimal.valueOf(remainingCents, 2)

    val exceededAmount: BigDecimal
        get() = if (remainingCents < 0L) BigDecimal.valueOf(-remainingCents, 2) else BigDecimal.ZERO
}

@Immutable
data class MetricsData(
    val months: List<MonthlyExpenseData>,
    val selectedPeriod: MetricsPeriod,
    val selectedTab: MetricsTab = MetricsTab.FLOW,
    val incomeMonths: List<MonthlyExpenseData> = emptyList(),
    val cashFlowMonths: List<MonthlyCashFlowData> = emptyList(),
    val totalIncome: BigDecimal = BigDecimal.ZERO,
    val totalExpense: BigDecimal = BigDecimal.ZERO,
    val netBalance: BigDecimal = BigDecimal.ZERO,
    val savingsRate: Float? = null,
    val expenseCategories: List<CategoryBreakdownItem> = emptyList(),
    val incomeCategories: List<CategoryBreakdownItem> = emptyList(),
    val flowSegments: List<CashFlowSegment> = emptyList(),
    val categoryBudgets: List<CategoryBudgetProgress> = emptyList(),
    val availableBudgetCategories: List<String> = emptyList(),
    val currentMonthLabel: String = ""
) {
    val hasExpenses: Boolean
        get() = months.any { it.total.signum() > 0 }

    val hasIncome: Boolean
        get() = incomeMonths.any { it.total.signum() > 0 }

    val hasAnyData: Boolean
        get() = hasExpenses || hasIncome
}
