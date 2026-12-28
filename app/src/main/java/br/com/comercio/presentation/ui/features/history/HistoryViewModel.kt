package br.com.comercio.presentation.ui.features.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import br.com.comercio.data.model.TransactionType
import br.com.comercio.data.repository.RepositoryProvider
import br.com.comercio.domain.model.TransactionListItem
import br.com.comercio.domain.recurring.RecurringPeriodKey
import br.com.comercio.domain.repository.RecurringTransactionRepository
import br.com.comercio.domain.repository.TransactionRepository
import br.com.comercio.presentation.ui.common.MonthPeriod
import br.com.comercio.presentation.ui.common.UiState
import br.com.comercio.presentation.ui.common.UserErrorMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

enum class HistoryFilter(val label: String) {
    ALL("Tudo"),
    INCOME("Entradas"),
    EXPENSE("Saídas"),
    PROJECTED("Previstos")
}

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModel(
    private val repository: TransactionRepository,
    private val recurringRepository: RecurringTransactionRepository
) : ViewModel() {

    private val referenceMillis = System.currentTimeMillis()

    private val _selectedPeriod = MutableStateFlow(currentMonth(referenceMillis))
    val selectedPeriod: StateFlow<MonthPeriod> = _selectedPeriod.asStateFlow()
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()
    private val _selectedFilter = MutableStateFlow(HistoryFilter.ALL)
    val selectedFilter: StateFlow<HistoryFilter> = _selectedFilter.asStateFlow()
    private val allHistoryLimit = MutableStateFlow(INITIAL_HISTORY_LIMIT)
    private val loadedAllHistoryCount = MutableStateFlow(0)

    val canLoadMore: StateFlow<Boolean> = combine(
        _selectedPeriod,
        allHistoryLimit,
        loadedAllHistoryCount
    ) { period, limit, loadedCount ->
        period == MonthPeriod.GERAL && loadedCount >= limit
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private val rowsFlow = _selectedPeriod
        .flatMapLatest { period ->
            if (period == MonthPeriod.GERAL) {
                allHistoryLimit.flatMapLatest { limit ->
                    repository.observeLatest(limit).map { transactions ->
                        loadedAllHistoryCount.value = transactions.size
                        transactions.map { transaction ->
                            TransactionListItem(transaction, isProjected = false)
                        }
                    }
                }
            } else {
                val (start, end) = checkNotNull(period.bounds(referenceMillis))
                repository.observeMonthRows(start, end)
            }
        }
        .distinctUntilChanged()

    val uiState: StateFlow<UiState<Map<String, List<TransactionListItem>>>> =
        combine(rowsFlow, _searchQuery, _selectedFilter) { rows, query, filter ->
            val trimmedQuery = query.trim()
            val filtered = rows.filter { item ->
                val matchesFilter = when (filter) {
                    HistoryFilter.ALL -> true
                    HistoryFilter.INCOME -> item.transaction.type == TransactionType.INCOME
                    HistoryFilter.EXPENSE -> item.transaction.type == TransactionType.EXPENSE
                    HistoryFilter.PROJECTED -> item.isProjected
                }
                val matchesQuery = trimmedQuery.isEmpty() ||
                    item.transaction.category.contains(trimmedQuery, ignoreCase = true) ||
                    item.transaction.description.contains(trimmedQuery, ignoreCase = true)
                matchesFilter && matchesQuery
            }
            val grouped = filtered.groupBy { friendlyDate(it.transaction.timestamp) }
            UiState.Success<Map<String, List<TransactionListItem>>>(grouped) as UiState<Map<String, List<TransactionListItem>>>
        }
            .catch {
                emit(
                    UiState.Error(
                        UserErrorMessage.from(it, "Não foi possível carregar o histórico."),
                        it
                    )
                )
            }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState.Loading)

    fun selectPeriod(period: MonthPeriod) {
        _selectedPeriod.value = period
    }

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
    }

    fun selectFilter(filter: HistoryFilter) {
        _selectedFilter.value = filter
    }

    fun clearFilters() {
        _searchQuery.value = ""
        _selectedFilter.value = HistoryFilter.ALL
    }

    fun loadMore() {
        if (!canLoadMore.value) return
        allHistoryLimit.update { current -> current + HISTORY_PAGE_SIZE }
    }

    suspend fun deleteItem(item: TransactionListItem) {
        withContext(Dispatchers.IO) {
            if (item.isProjected) {
                val recurringId = item.recurringId ?: return@withContext
                val periodKey = item.transaction.recurringPeriodKey ?: run {
                    val template = recurringRepository.getById(recurringId)
                        ?: return@withContext
                    val calendar = java.util.Calendar.getInstance().apply {
                        timeInMillis = item.transaction.timestamp
                    }
                    RecurringPeriodKey.forTimestamp(template.frequency, calendar)
                }
                recurringRepository.excludePeriod(recurringId, periodKey)
            } else {
                repository.deleteById(item.transaction.id)
            }
        }
    }

    suspend fun confirmProjection(item: TransactionListItem) {
        val recurringId = item.recurringId ?: return
        withContext(Dispatchers.IO) {
            recurringRepository.materializeProjection(
                recurringId = recurringId,
                timestamp = item.transaction.timestamp
            )
        }
    }

    companion object {
        private const val HISTORY_PAGE_SIZE = 200
        private const val INITIAL_HISTORY_LIMIT = HISTORY_PAGE_SIZE

        private fun currentMonth(reference: Long): MonthPeriod {
            val ordinal = java.util.Calendar.getInstance()
                .apply { timeInMillis = reference }
                .get(java.util.Calendar.MONTH)
            return MonthPeriod.entries[ordinal]
        }

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val context = checkNotNull(
                    this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                ) { "Application não disponível" }
                HistoryViewModel(
                    repository = RepositoryProvider.provideTransactionRepository(context),
                    recurringRepository = RepositoryProvider.provideRecurringTransactionRepository(context)
                )
            }
        }
    }
}
