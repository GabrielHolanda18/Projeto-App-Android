package br.com.comercio.presentation.ui.features.metrics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import br.com.comercio.data.local.database.dao.MonthlyExpenseTotal
import br.com.comercio.data.model.CategoryBudgetEntity
import br.com.comercio.data.model.TransactionEntity
import br.com.comercio.data.model.TransactionType
import br.com.comercio.data.repository.RepositoryProvider
import br.com.comercio.domain.repository.CategoryBudgetRepository
import br.com.comercio.domain.repository.TransactionRepository
import br.com.comercio.presentation.ui.common.UiState
import br.com.comercio.presentation.ui.common.UserErrorMessage
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Calendar
import java.util.Locale
import kotlin.math.floor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class MetricsViewModel(
    repository: TransactionRepository,
    private val budgetRepository: CategoryBudgetRepository,
    referenceMillis: Long = System.currentTimeMillis()
) : ViewModel() {

    private val selectedPeriod = MutableStateFlow(MetricsPeriod.SIX_MONTHS)
    private val selectedTab = MutableStateFlow(MetricsTab.FLOW)
    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()
    private val currentMonthLabel = CategoryBudgetProgressMapper.currentMonthLabel(referenceMillis)

    private val periodSnapshotFlow = selectedPeriod.flatMapLatest { period ->
        val range = MetricsPeriodMapper.range(referenceMillis, period)
        repository.observeBetween(range.first, range.second)
            .map { transactions ->
                PeriodSnapshot(
                    metricsData = MetricsPeriodMapper.fromTransactions(
                        transactions = transactions,
                        referenceMillis = referenceMillis,
                        period = period
                    ),
                    currentMonthSpentByCategoryKey =
                        CategoryBudgetProgressMapper.currentMonthSpentCentsByCategory(
                            transactions = transactions,
                            referenceMillis = referenceMillis
                        )
                )
            }
    }

    private val budgetsFlow = budgetRepository.observeAll()
    private val categoriesFlow = repository.observeCategories().catch { emit(emptyList()) }

    val uiState: StateFlow<UiState<MetricsData>> =
        combine(
            periodSnapshotFlow,
            budgetsFlow,
            categoriesFlow,
            selectedTab
        ) { snapshot, budgets, dbCategories, tab ->
            val budgetProgress = CategoryBudgetProgressMapper.buildProgressList(
                budgets = budgets,
                currentMonthSpentByCategoryKey = snapshot.currentMonthSpentByCategoryKey
            )
            val suggestedCategories = CategoryBudgetProgressMapper.mergeSuggestedCategories(
                dbCategories = dbCategories,
                budgets = budgets
            )
            snapshot.metricsData.copy(
                selectedTab = tab,
                categoryBudgets = budgetProgress,
                availableBudgetCategories = suggestedCategories,
                currentMonthLabel = currentMonthLabel
            )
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

    fun clearError() {
        _errorMessage.value = null
    }

    fun saveBudget(category: String, monthlyLimitCents: Long) {
        val normalized = category.trim()
        if (normalized.isEmpty() || monthlyLimitCents <= 0L) return
        viewModelScope.launch {
            try {
                budgetRepository.upsert(
                    category = normalized,
                    monthlyLimitCents = monthlyLimitCents
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                _errorMessage.value = UserErrorMessage.from(
                    e,
                    "Não foi possível salvar a meta."
                )
            }
        }
    }

    fun deleteBudget(category: String) {
        val normalized = category.trim()
        if (normalized.isEmpty()) return
        viewModelScope.launch {
            try {
                budgetRepository.delete(normalized)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                _errorMessage.value = UserErrorMessage.from(
                    e,
                    "Não foi possível remover a meta."
                )
            }
        }
    }

    private data class PeriodSnapshot(
        val metricsData: MetricsData,
        val currentMonthSpentByCategoryKey: Map<String, Long>
    )

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val context = checkNotNull(
                    this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                ) { "Application não disponível" }
                MetricsViewModel(
                    repository = RepositoryProvider.provideTransactionRepository(context),
                    budgetRepository = RepositoryProvider.provideCategoryBudgetRepository(context)
                )
            }
        }
    }
}

internal object CategoryBudgetProgressMapper {

    private val HUNDRED = BigDecimal("100")
    private val WARNING_THRESHOLD = BigDecimal("80")
    private val DOT_THOUSANDS_ONLY_REGEX = Regex("""^\d{1,3}(?:\.\d{3})+$""")
    private const val MAX_LIMIT_CENTS = 99_999_999_99L // R$ 999.999.999,99

    private val monthLabels = listOf(
        "Jan", "Fev", "Mar", "Abr", "Mai", "Jun",
        "Jul", "Ago", "Set", "Out", "Nov", "Dez"
    )

    private val defaultExpenseCategories = listOf(
        "Alimentação",
        "Moradia",
        "Transporte",
        "Contas",
        "Saúde",
        "Lazer",
        "Compras",
        "Outros"
    )

    fun currentMonthRange(referenceMillis: Long): Pair<Long, Long> {
        val start = Calendar.getInstance().apply {
            timeInMillis = referenceMillis
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val end = (start.clone() as Calendar).apply {
            add(Calendar.MONTH, 1)
        }
        return start.timeInMillis to end.timeInMillis
    }

    fun currentMonthLabel(referenceMillis: Long): String {
        val calendar = Calendar.getInstance().apply {
            timeInMillis = referenceMillis
        }
        val monthName = monthLabels[calendar.get(Calendar.MONTH)]
        val year = calendar.get(Calendar.YEAR)
        return "$monthName/$year"
    }

    fun currentMonthSpentCentsByCategory(
        transactions: List<TransactionEntity>,
        referenceMillis: Long
    ): Map<String, Long> {
        val (monthStart, monthEnd) = currentMonthRange(referenceMillis)
        val totals = HashMap<String, Long>()
        transactions.forEach { tx ->
            if (tx.type != TransactionType.EXPENSE) return@forEach
            if (tx.timestamp < monthStart || tx.timestamp >= monthEnd) return@forEach
            val key = normalizeCategoryKey(tx.category)
            val cents = bigDecimalToCents(tx.amount)
            totals[key] = (totals[key] ?: 0L) + cents
        }
        return totals
    }

    fun evaluateStatus(spentCents: Long, limitCents: Long): BudgetStatus {
        val safeSpent = spentCents.coerceAtLeast(0L)
        if (limitCents <= 0L) return BudgetStatus.EXCEEDED
        val spentBd = BigDecimal.valueOf(safeSpent)
        val limitBd = BigDecimal.valueOf(limitCents)
        return when {
            safeSpent >= limitCents -> BudgetStatus.EXCEEDED
            spentBd.multiply(HUNDRED) >= limitBd.multiply(WARNING_THRESHOLD) -> BudgetStatus.WARNING
            else -> BudgetStatus.OK
        }
    }

    fun computePercentage(spentCents: Long, limitCents: Long): Float {
        val safeSpent = spentCents.coerceAtLeast(0L)
        if (limitCents <= 0L) return if (safeSpent > 0L) 100f else 0f
        if (safeSpent == 0L) return 0f
        return BigDecimal.valueOf(safeSpent)
            .multiply(HUNDRED)
            .divide(BigDecimal.valueOf(limitCents), 1, RoundingMode.DOWN)
            .toFloat()
    }

    fun buildProgress(
        budget: CategoryBudgetEntity,
        spentCents: Long
    ): CategoryBudgetProgress {
        val safeSpent = spentCents.coerceAtLeast(0L)
        val limitCents = budget.monthlyLimitCents
        val remainingCents = limitCents - safeSpent
        val percentage = computePercentage(safeSpent, limitCents)
        val progressFraction = if (limitCents > 0L) {
            (safeSpent.toDouble() / limitCents.toDouble()).toFloat().coerceIn(0f, 1f)
        } else {
            1f
        }
        val status = evaluateStatus(safeSpent, limitCents)
        return CategoryBudgetProgress(
            category = budget.category.trim(),
            spentCents = safeSpent,
            limitCents = limitCents,
            remainingCents = remainingCents,
            percentage = percentage,
            progressFraction = progressFraction,
            status = status
        )
    }

    fun buildProgressList(
        budgets: List<CategoryBudgetEntity>,
        currentMonthSpentByCategoryKey: Map<String, Long>
    ): List<CategoryBudgetProgress> =
        budgets
            .map { budget ->
                val key = normalizeCategoryKey(budget.category)
                val spentCents = currentMonthSpentByCategoryKey[key] ?: 0L
                buildProgress(budget, spentCents)
            }
            .sortedWith(
                compareByDescending<CategoryBudgetProgress> { it.percentage }
                    .thenByDescending { it.spentCents }
                    .thenBy { it.category.lowercase(Locale.ROOT) }
            )

    fun mergeSuggestedCategories(
        dbCategories: List<String>,
        budgets: List<CategoryBudgetEntity>
    ): List<String> {
        val budgetedKeys = budgets.mapTo(HashSet()) { normalizeCategoryKey(it.category) }
        val seen = LinkedHashMap<String, String>()
        (dbCategories + defaultExpenseCategories).forEach { raw ->
            val trimmed = raw.trim()
            if (trimmed.isNotEmpty()) {
                val key = trimmed.lowercase(Locale.ROOT)
                seen.putIfAbsent(key, trimmed)
            }
        }
        val unbudgeted = seen.entries
            .filter { it.key !in budgetedKeys }
            .map { it.value }
            .sortedBy { it.lowercase(Locale.ROOT) }
        val budgeted = seen.entries
            .filter { it.key in budgetedKeys }
            .map { it.value }
            .sortedBy { it.lowercase(Locale.ROOT) }
        return unbudgeted + budgeted
    }

    fun parseBudgetLimitToCents(input: String): Long? {
        val trimmed = input
            .replace("R$", "", ignoreCase = true)
            .replace(" ", "")
            .trim()
        if (trimmed.isEmpty() || trimmed.length > 24) return null

        val normalized = when {
            trimmed.contains(',') && trimmed.contains('.') -> {
                if (trimmed.lastIndexOf(',') > trimmed.lastIndexOf('.')) {
                    trimmed.replace(".", "").replace(',', '.')
                } else {
                    trimmed.replace(",", "")
                }
            }
            trimmed.contains(',') -> trimmed.replace(',', '.')
            DOT_THOUSANDS_ONLY_REGEX.matches(trimmed) -> trimmed.replace(".", "")
            else -> trimmed
        }

        return runCatching {
            val amount = normalized.toBigDecimal()
            require(amount.signum() > 0)
            require(amount.scale() <= 2)
            val cents = amount.setScale(2, RoundingMode.UNNECESSARY)
                .movePointRight(2)
                .longValueExact()
            require(cents in 1L..MAX_LIMIT_CENTS)
            cents
        }.getOrNull()
    }

    fun formatCentsForInput(cents: Long): String {
        if (cents <= 0L) return ""
        val integerPart = cents / 100L
        val decimalPart = cents % 100L
        return String.format(Locale.ROOT, "%d,%02d", integerPart, decimalPart)
    }

    fun formatBudgetPercentage(percentage: Float): String {
        val safe = percentage.takeIf { it.isFinite() && it >= 0f } ?: 0f
        return when {
            safe == 0f -> "0%"
            safe < 10f && safe % 1f != 0f ->
                String.format(Locale.ROOT, "%.1f%%", safe).replace('.', ',')
            else -> "${floor(safe.toDouble()).toInt()}%"
        }
    }

    fun bigDecimalToCents(value: BigDecimal): Long =
        value.max(BigDecimal.ZERO)
            .setScale(2, RoundingMode.HALF_UP)
            .movePointRight(2)
            .longValueExact()

    fun normalizeCategoryKey(category: String): String =
        category.trim().ifBlank { "Outros" }.lowercase(Locale.ROOT)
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
