package br.com.comercio.presentation.ui.features.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import br.com.comercio.data.repository.RepositoryProvider
import br.com.comercio.domain.repository.TransactionRepository
import br.com.comercio.presentation.ui.common.TimePeriod
import br.com.comercio.presentation.ui.common.UiState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class DashboardViewModel(
    private val repository: TransactionRepository
) : ViewModel() {

    private val referenceMillis = System.currentTimeMillis()

    private val dayBounds = TimePeriod.TODAY.bounds(referenceMillis)
    private val monthBounds = TimePeriod.THIS_MONTH.bounds(referenceMillis)
    private val yearBounds = TimePeriod.THIS_YEAR.bounds(referenceMillis)

    val uiState: StateFlow<UiState<DashboardData>> =
        combine(
            repository.observeSummaryDay(dayBounds.first, dayBounds.second),
            repository.observeSummaryMonth(monthBounds.first, monthBounds.second),
            repository.observeSummaryYear(yearBounds.first, yearBounds.second)
        ) { day, month, year ->
            DashboardData(
                today = day.firstOrNull(),
                thisMonth = month.firstOrNull(),
                thisYear = year.firstOrNull()
            )
        }
            .map<DashboardData, UiState<DashboardData>> { UiState.Success(it) }
            .catch { emit(UiState.Error(it.message ?: "Falha ao carregar o dashboard.", it)) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState.Loading)

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val context = checkNotNull(this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]) {
                    "Application não disponível"
                }
                DashboardViewModel(RepositoryProvider.provideTransactionRepository(context))
            }
        }
    }
}