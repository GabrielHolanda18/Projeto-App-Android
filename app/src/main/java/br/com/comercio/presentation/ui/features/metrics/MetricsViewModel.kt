package br.com.comercio.presentation.ui.features.metrics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import br.com.comercio.data.local.database.dao.MonthlyExpenseTotal
import br.com.comercio.data.model.TransactionEntity
import br.com.comercio.data.model.TransactionType
import br.com.comercio.data.repository.RepositoryProvider
import br.com.comercio.domain.repository.TransactionRepository
import br.com.comercio.presentation.ui.common.UiState
import br.com.comercio.presentation.ui.common.UserErrorMessage
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@OptIn(ExperimentalCoroutinesApi::class)
class MetricsViewModel(
    repository: TransactionRepository,
    referenceMillis: Long = System.currentTimeMillis()
) : ViewModel() {

    private val selectedPeriod = MutableStateFlow(MetricsPeriod.SIX_MONTHS)
    private val selectedTab = MutableStateFlow(MetricsTab.FLOW)

    private val periodMetricsFlow = selectedPeriod.flatMapLatest { period ->
        val range = MetricsPeriodMapper.range(referenceMillis, period)
        repository.observeBetween(range.first, range.second)
            .map { transactions ->
                MetricsPeriodMapper.fromTransactions(
                    transactions = transactions,
                    referenceMillis = referenceMillis,
                    period = period
                )
            }
    }

    val uiState: StateFlow<UiState<MetricsData>> =
        combine(periodMetricsFlow, selectedTab) { metricsData, tab ->
            metricsData.copy(selectedTab = tab)
        }
            .map<MetricsData, UiState<MetricsData>> { UiState.Success(it) }
            .catch { cause ->
                emit(
                    UiState.Error(
                        UserErrorMessage.from(cause, "Não foi possível carregar as análises."),
                        cause
                    )
                )
            }
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState.Loading)

    fun selectPeriod(period: MetricsPeriod) {
        selectedPeriod.value = period
    }

    fun selectTab(tab: MetricsTab) {
        selectedTab.value = tab
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val context = checkNotNull(
                    this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                ) { "Application não disponível" }
                MetricsViewModel(
                    repository = RepositoryProvider.provideTransactionRepository(context)
                )
            }
        }
    }
}

internal object MetricsPeriodMapper {

    private const val MAX_SANKEY_EXPENSE_CATEGORIES = 4
    private val HUNDRED = BigDecimal("100")

    private val monthLabels = listOf(
        "Jan", "Fev", "Mar", "Abr", "Mai", "Jun",
        "Jul", "Ago", "Set", "Out", "Nov", "Dez"
    )

    fun range(
        referenceMillis: Long,
        period: MetricsPeriod = MetricsPeriod.SIX_MONTHS
    ): Pair<Long, Long> {
        val monthCount = period.monthCount
        val currentMonth = startOfMonth(referenceMillis)
        val start = currentMonth.copy().apply { add(Calendar.MONTH, -(monthCount - 1)) }
        val end = currentMonth.copy().apply { add(Calendar.MONTH, 1) }
        return start.timeInMillis to end.timeInMillis
    }

    fun toMetricsData(
        totals: List<MonthlyExpenseTotal>,
        referenceMillis: Long,
        period: MetricsPeriod = MetricsPeriod.SIX_MONTHS
    ): MetricsData {
        val monthCount = period.monthCount
        val totalsByPeriod = totals.associateBy(MonthlyExpenseTotal::periodKey)
        val currentMonth = startOfMonth(referenceMillis)
        val currentPeriodKey = currentMonth.periodKey()
        val firstMonth = currentMonth.copy().apply { add(Calendar.MONTH, -(monthCount - 1)) }
        val months = List(monthCount) { index ->
            val month = firstMonth.copy().apply { add(Calendar.MONTH, index) }
            val key = month.periodKey()
            MonthlyExpenseData(
                periodKey = key,
                month = monthLabels[month.get(Calendar.MONTH)],
                total = totalsByPeriod[key]?.total?.max(BigDecimal.ZERO) ?: BigDecimal.ZERO,
                isCurrentMonth = key == currentPeriodKey
            )
        }
        val totalExpense = months.fold(BigDecimal.ZERO) { acc, item -> acc + item.total }
        return MetricsData(
            months = months,
            selectedPeriod = period,
            totalExpense = totalExpense,
            netBalance = totalExpense.negate()
        )
    }

    fun fromTransactions(
        transactions: List<TransactionEntity>,
        referenceMillis: Long,
        period: MetricsPeriod = MetricsPeriod.SIX_MONTHS,
        selectedTab: MetricsTab = MetricsTab.FLOW
    ): MetricsData {
        val (rangeStart, rangeEnd) = range(referenceMillis, period)
        val monthCount = period.monthCount
        val currentMonth = startOfMonth(referenceMillis)
        val currentPeriodKey = currentMonth.periodKey()
        val firstMonth = currentMonth.copy().apply { add(Calendar.MONTH, -(monthCount - 1)) }

        val periodSlots = List(monthCount) { index ->
            val month = firstMonth.copy().apply { add(Calendar.MONTH, index) }
            month.periodKey() to monthLabels[month.get(Calendar.MONTH)]
        }

        val expensesByPeriod = HashMap<String, BigDecimal>(monthCount)
        val incomeByPeriod = HashMap<String, BigDecimal>(monthCount)
        val expenseCategoryBuckets = LinkedHashMap<String, CategoryAccumulator>()
        val incomeCategoryBuckets = LinkedHashMap<String, CategoryAccumulator>()

        val calendar = Calendar.getInstance()
        var totalIncome = BigDecimal.ZERO
        var totalExpense = BigDecimal.ZERO

        transactions.forEach { tx ->
            if (tx.timestamp < rangeStart || tx.timestamp >= rangeEnd) return@forEach
            val amount = tx.amount.max(BigDecimal.ZERO)
            calendar.timeInMillis = tx.timestamp
            val key = calendar.periodKey()
            val cleanCategory = tx.category.trim().ifBlank { "Outros" }
            val categoryKey = cleanCategory.lowercase(Locale.ROOT)

            when (tx.type) {
                TransactionType.EXPENSE -> {
                    totalExpense += amount
                    expensesByPeriod[key] = (expensesByPeriod[key] ?: BigDecimal.ZERO) + amount
                    val acc = expenseCategoryBuckets.getOrPut(categoryKey) {
                        CategoryAccumulator(displayName = cleanCategory)
                    }
                    acc.total += amount
                    acc.count += 1
                }

                TransactionType.INCOME -> {
                    totalIncome += amount
                    incomeByPeriod[key] = (incomeByPeriod[key] ?: BigDecimal.ZERO) + amount
                    val acc = incomeCategoryBuckets.getOrPut(categoryKey) {
                        CategoryAccumulator(displayName = cleanCategory)
                    }
                    acc.total += amount
                    acc.count += 1
                }
            }
        }

        val expenseMonths = periodSlots.map { (key, label) ->
            MonthlyExpenseData(
                periodKey = key,
                month = label,
                total = expensesByPeriod[key] ?: BigDecimal.ZERO,
                isCurrentMonth = key == currentPeriodKey
            )
        }
        val incomeMonths = periodSlots.map { (key, label) ->
            MonthlyExpenseData(
                periodKey = key,
                month = label,
                total = incomeByPeriod[key] ?: BigDecimal.ZERO,
                isCurrentMonth = key == currentPeriodKey
            )
        }
        val cashFlowMonths = periodSlots.map { (key, label) ->
            val income = incomeByPeriod[key] ?: BigDecimal.ZERO
            val expense = expensesByPeriod[key] ?: BigDecimal.ZERO
            MonthlyCashFlowData(
                periodKey = key,
                month = label,
                income = income,
                expense = expense,
                netBalance = income - expense,
                isCurrentMonth = key == currentPeriodKey
            )
        }

        val netBalance = totalIncome - totalExpense
        val savingsRate = if (totalIncome.signum() > 0) {
            netBalance.multiply(HUNDRED)
                .divide(totalIncome, 1, RoundingMode.HALF_UP)
                .toFloat()
        } else {
            null
        }

        val expenseCategories = buildCategoryRanking(expenseCategoryBuckets, totalExpense)
        val incomeCategories = buildCategoryRanking(incomeCategoryBuckets, totalIncome)
        val flowSegments = buildFlowSegments(
            expenseCategories = expenseCategories,
            totalIncome = totalIncome,
            totalExpense = totalExpense,
            netBalance = netBalance
        )

        return MetricsData(
            months = expenseMonths,
            selectedPeriod = period,
            selectedTab = selectedTab,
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

    private fun buildCategoryRanking(
        buckets: Map<String, CategoryAccumulator>,
        grandTotal: BigDecimal
    ): List<CategoryBreakdownItem> {
        if (buckets.isEmpty() || grandTotal.signum() <= 0) return emptyList()
        return buckets.values
            .filter { it.total.signum() > 0 }
            .sortedWith(
                compareByDescending<CategoryAccumulator> { it.total }
                    .thenBy { it.displayName.lowercase(Locale.ROOT) }
            )
            .map { bucket ->
                val percentage = bucket.total
                    .multiply(HUNDRED)
                    .divide(grandTotal, 1, RoundingMode.HALF_UP)
                    .toFloat()
                CategoryBreakdownItem(
                    category = bucket.displayName,
                    total = bucket.total,
                    percentage = percentage,
                    transactionCount = bucket.count
                )
            }
    }

    private fun buildFlowSegments(
        expenseCategories: List<CategoryBreakdownItem>,
        totalIncome: BigDecimal,
        totalExpense: BigDecimal,
        netBalance: BigDecimal
    ): List<CashFlowSegment> {
        val flowBase = totalIncome.max(totalExpense)
        if (flowBase.signum() <= 0) return emptyList()

        val segments = mutableListOf<CashFlowSegment>()
        val topCategories = expenseCategories.take(MAX_SANKEY_EXPENSE_CATEGORIES)
        val remainingCategories = expenseCategories.drop(MAX_SANKEY_EXPENSE_CATEGORIES)

        topCategories.forEach { category ->
            segments.add(
                CashFlowSegment(
                    label = category.category,
                    amount = category.total,
                    percentage = percentageOf(category.total, flowBase),
                    isRemainingBalance = false
                )
            )
        }

        if (remainingCategories.isNotEmpty()) {
            val othersAmount = remainingCategories.fold(BigDecimal.ZERO) { acc, item ->
                acc + item.total
            }
            if (othersAmount.signum() > 0) {
                segments.add(
                    CashFlowSegment(
                        label = "Outros gastos",
                        amount = othersAmount,
                        percentage = percentageOf(othersAmount, flowBase),
                        isRemainingBalance = false
                    )
                )
            }
        }

        if (netBalance.signum() > 0) {
            segments.add(
                CashFlowSegment(
                    label = "Saldo livre",
                    amount = netBalance,
                    percentage = percentageOf(netBalance, flowBase),
                    isRemainingBalance = true
                )
            )
        }

        return segments
    }

    private fun percentageOf(part: BigDecimal, total: BigDecimal): Float {
        if (total.signum() <= 0 || part.signum() <= 0) return 0f
        return part.multiply(HUNDRED)
            .divide(total, 1, RoundingMode.HALF_UP)
            .toFloat()
    }

    private class CategoryAccumulator(
        val displayName: String,
        var total: BigDecimal = BigDecimal.ZERO,
        var count: Int = 0
    )

    private fun startOfMonth(referenceMillis: Long): Calendar =
        Calendar.getInstance().apply {
            timeInMillis = referenceMillis
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

    private fun Calendar.periodKey(): String = String.format(
        Locale.ROOT,
        "%04d-%02d",
        get(Calendar.YEAR),
        get(Calendar.MONTH) + 1
    )

    @Suppress("UNCHECKED_CAST")
    private fun Calendar.copy(): Calendar = clone() as Calendar
}
