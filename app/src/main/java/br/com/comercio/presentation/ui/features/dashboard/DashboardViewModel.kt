package br.com.comercio.presentation.ui.features.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import br.com.comercio.data.local.database.dao.CategoryTotal
import br.com.comercio.data.model.TransactionEntity
import br.com.comercio.data.model.TransactionType
import br.com.comercio.data.repository.RepositoryProvider
import br.com.comercio.domain.model.TransactionListItem
import br.com.comercio.domain.repository.TransactionRepository
import br.com.comercio.presentation.ui.common.MonthPeriod
import br.com.comercio.presentation.ui.common.UiState
import br.com.comercio.presentation.ui.common.UserErrorMessage
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Calendar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModel(
    private val repository: TransactionRepository
) : ViewModel() {

    private val referenceMillis = System.currentTimeMillis()

    private val _selectedPeriod = MutableStateFlow(currentMonth(referenceMillis))
    val selectedPeriod: StateFlow<MonthPeriod> = _selectedPeriod.asStateFlow()

    private val recentTransactionsFlow: Flow<List<TransactionEntity>> =
        repository.observeAll()
            .map { transactions ->
                transactions
                    .sortedByDescending { it.timestamp }
                    .take(RECENT_TRANSACTIONS_LIMIT)
            }
            .distinctUntilChanged()

    val uiState: StateFlow<UiState<DashboardData>> =
        combine(
            _selectedPeriod.flatMapLatest(::observePeriodData),
            recentTransactionsFlow
        ) { dashboardData, recentTransactions ->
            dashboardData.copy(recentTransactions = recentTransactions)
        }
            .map<DashboardData, UiState<DashboardData>> { UiState.Success(it) }
            .catch { error ->
                if (error is CancellationException) throw error
                emit(
                    UiState.Error(
                        UserErrorMessage.from(error, "Não foi possível carregar o início."),
                        error
                    )
                )
            }
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState.Loading)

    private fun observePeriodData(period: MonthPeriod): Flow<DashboardData> =
        if (period == MonthPeriod.GERAL) {
            val (start, end) = periodBounds(period)
            combine(
                observeTotalsFor(period, start, end),
                repository.observeExpensesByCategory(start, end)
            ) { totals, categories ->
                buildDashboardData(
                    confirmedIncome = totals.first,
                    confirmedExpense = totals.second,
                    categories = categories
                )
            }
        } else {
            val (start, end) = periodBounds(period)
            repository.observeMonthRows(start, end)
                .map { rows -> buildDashboardData(rows) }
        }

    private fun buildDashboardData(rows: List<TransactionListItem>): DashboardData {
        var income = BigDecimal.ZERO
        var expense = BigDecimal.ZERO
        var projectedIncome = BigDecimal.ZERO
        var projectedExpense = BigDecimal.ZERO
        val byCategory = linkedMapOf<String, BigDecimal>()

        rows.forEach { row ->
            val amount = row.transaction.amount
            when (row.transaction.type) {
                TransactionType.INCOME -> {
                    if (row.isProjected) projectedIncome += amount else income += amount
                }
                TransactionType.EXPENSE -> {
                    if (row.isProjected) projectedExpense += amount else expense += amount
                    byCategory[row.transaction.category] =
                        (byCategory[row.transaction.category] ?: BigDecimal.ZERO) + amount
                }
            }
        }

        val totalIncome = income + projectedIncome
        val totalExpense = expense + projectedExpense
        val slices = buildSlices(
            byCategory.map { (key, total) -> CategoryTotal(key, total) }
        )

        return DashboardData(
            income = income,
            expense = expense,
            projectedIncome = projectedIncome,
            projectedExpense = projectedExpense,
            totalIncome = totalIncome,
            totalExpense = totalExpense,
            projectedNet = totalIncome - totalExpense,
            slices = slices
        )
    }

    private fun buildDashboardData(
        confirmedIncome: BigDecimal,
        confirmedExpense: BigDecimal,
        categories: List<CategoryTotal>
    ): DashboardData = DashboardData(
        income = confirmedIncome,
        expense = confirmedExpense,
        projectedIncome = BigDecimal.ZERO,
        projectedExpense = BigDecimal.ZERO,
        totalIncome = confirmedIncome,
        totalExpense = confirmedExpense,
        projectedNet = confirmedIncome - confirmedExpense,
        slices = buildSlices(categories)
    )

    private fun observeTotalsFor(
        period: MonthPeriod,
        start: Long,
        end: Long
    ): Flow<Triple<BigDecimal, BigDecimal, BigDecimal>> =
        if (period == MonthPeriod.GERAL) {
            repository.observeTotals(start, end).map {
                Triple(it.totalIncome, it.totalExpense, it.net)
            }
        } else {
            repository.observeSummaryMonth(start, end).map { list ->
                val summary = list.firstOrNull()
                Triple(
                    summary?.totalIncome ?: BigDecimal.ZERO,
                    summary?.totalExpense ?: BigDecimal.ZERO,
                    summary?.net ?: BigDecimal.ZERO
                )
            }
        }

    private fun periodBounds(period: MonthPeriod): Pair<Long, Long> =
        period.bounds(referenceMillis) ?: (0L to Long.MAX_VALUE)

    private fun buildSlices(categories: List<CategoryTotal>): List<DashboardSlice> {
        val sorted = categories
            .filter { it.total.signum() > 0 }
            .sortedByDescending { it.total }
        val total = sorted.fold(BigDecimal.ZERO) { acc, item -> acc + item.total }
        if (total.signum() == 0) return emptyList()
        return sorted.map { category ->
            DashboardSlice(
                categoryKey = category.categoryKey,
                value = category.total,
                fraction = category.total
                    .divide(total, 4, RoundingMode.HALF_UP)
                    .toFloat()
            )
        }
    }

    fun selectPeriod(period: MonthPeriod) {
        _selectedPeriod.value = period
    }

    companion object {
        internal const val RECENT_TRANSACTIONS_LIMIT = 5

        private fun currentMonth(reference: Long): MonthPeriod {
            val ordinal = Calendar.getInstance()
                .apply { timeInMillis = reference }
                .get(Calendar.MONTH)
            return MonthPeriod.entries[ordinal]
        }

        val Factory = viewModelFactory {
            initializer {
                val context = checkNotNull(
                    this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                ) { "Application não disponível" }
                DashboardViewModel(
                    repository = RepositoryProvider.provideTransactionRepository(context)
                )
            }
        }
    }
}
