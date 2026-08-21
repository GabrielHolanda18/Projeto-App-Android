package br.com.comercio.presentation.ui.features.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import br.com.comercio.data.local.database.dao.CategoryTotal
import br.com.comercio.data.repository.RepositoryProvider
import br.com.comercio.domain.repository.TransactionRepository
import br.com.comercio.presentation.ui.common.MonthPeriod
import br.com.comercio.presentation.ui.common.UiState
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Calendar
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
import kotlinx.coroutines.Dispatchers

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModel(
    private val repository: TransactionRepository
) : ViewModel() {

    private val referenceMillis = System.currentTimeMillis()

    private val _selectedPeriod = MutableStateFlow(currentMonth(referenceMillis))
    val selectedPeriod: StateFlow<MonthPeriod> = _selectedPeriod.asStateFlow()

    val uiState: StateFlow<UiState<DashboardData>> =
        _selectedPeriod.flatMapLatest { period ->
            val start = periodBounds(period).first
            val end = periodBounds(period).second
            combine(
                observeTotalsFor(period, start, end),
                repository.observeExpensesByCategory(start, end)
            ) { totals, categories ->
                DashboardData(
                    income = totals.first,
                    expense = totals.second,
                    net = totals.third,
                    slices = buildSlices(categories)
                )
            }
        }
            .map<DashboardData, UiState<DashboardData>> { UiState.Success(it) }
            .catch { emit(UiState.Error(it.message ?: "Falha ao carregar o dashboard.", it)) }
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState.Loading)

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
        val total = categories.fold(BigDecimal.ZERO) { acc, item -> acc + item.total }
        if (total.signum() == 0) return emptyList()
        return categories.map { category ->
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
                DashboardViewModel(RepositoryProvider.provideTransactionRepository(context))
            }
        }
    }
}