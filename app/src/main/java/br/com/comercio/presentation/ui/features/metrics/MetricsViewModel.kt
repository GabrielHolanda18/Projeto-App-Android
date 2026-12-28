package br.com.comercio.presentation.ui.features.metrics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import br.com.comercio.data.local.database.dao.MonthlyExpenseTotal
import br.com.comercio.data.repository.RepositoryProvider
import br.com.comercio.domain.repository.TransactionRepository
import br.com.comercio.presentation.ui.common.UiState
import br.com.comercio.presentation.ui.common.UserErrorMessage
import java.math.BigDecimal
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@OptIn(ExperimentalCoroutinesApi::class)
class MetricsViewModel(
    repository: TransactionRepository,
    referenceMillis: Long = System.currentTimeMillis()
) : ViewModel() {

    private val selectedPeriod = MutableStateFlow(MetricsPeriod.SIX_MONTHS)

    val uiState: StateFlow<UiState<MetricsData>> =
        selectedPeriod.flatMapLatest { period ->
            val range = MetricsPeriodMapper.range(referenceMillis, period)
            repository.observeMonthlyExpenses(range.first, range.second)
                .map { totals ->
                    MetricsPeriodMapper.toMetricsData(totals, referenceMillis, period)
                }
        }
            .map<MetricsData, UiState<MetricsData>> { UiState.Success(it) }
            .catch { cause ->
                emit(
                    UiState.Error(
                        UserErrorMessage.from(cause, "Não foi possível carregar as métricas."),
                        cause
                    )
                )
            }
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState.Loading)

    fun selectPeriod(period: MetricsPeriod) {
        selectedPeriod.value = period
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
        return MetricsData(months = months, selectedPeriod = period)
    }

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
