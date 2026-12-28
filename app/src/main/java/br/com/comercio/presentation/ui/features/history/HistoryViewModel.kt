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
import java.util.Calendar
import java.util.Locale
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

enum class HistoryDateRange(val label: String) {
    ALL("Todos"),
    LAST_7_DAYS("7 dias"),
    LAST_30_DAYS("30 dias"),
    THIS_MONTH("Este mês");

    fun bounds(referenceMillis: Long): Pair<Long, Long>? {
        if (this == ALL) return null
        val startCal = Calendar.getInstance().apply {
            timeInMillis = referenceMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val endCal = startCal.clone() as Calendar
        return when (this) {
            ALL -> null
            LAST_7_DAYS -> {
                startCal.add(Calendar.DAY_OF_YEAR, -6)
                endCal.add(Calendar.DAY_OF_YEAR, 1)
                startCal.timeInMillis to endCal.timeInMillis
            }
            LAST_30_DAYS -> {
                startCal.add(Calendar.DAY_OF_YEAR, -29)
                endCal.add(Calendar.DAY_OF_YEAR, 1)
                startCal.timeInMillis to endCal.timeInMillis
            }
            THIS_MONTH -> {
                startCal.set(Calendar.DAY_OF_MONTH, 1)
                endCal.set(Calendar.DAY_OF_MONTH, 1)
                endCal.add(Calendar.MONTH, 1)
                startCal.timeInMillis to endCal.timeInMillis
            }
        }
    }
}

internal fun extractAvailableCategories(
    rows: List<TransactionListItem>,
    selectedCategory: String? = null
): List<String> {
    val locale = Locale.forLanguageTag("pt-BR")
    val byKey = linkedMapOf<String, String>()
    rows.forEach { item ->
        val trimmed = item.transaction.category.trim()
        if (trimmed.isNotEmpty()) {
            val key = trimmed.lowercase(locale)
            if (!byKey.containsKey(key)) {
                byKey[key] = trimmed
            }
        }
    }
    val active = selectedCategory?.trim()?.takeIf { it.isNotEmpty() }
    if (active != null) {
        val key = active.lowercase(locale)
        if (!byKey.containsKey(key)) {
            byKey[key] = active
        }
    }
    return byKey.values.sortedWith(String.CASE_INSENSITIVE_ORDER)
}

internal fun applyHistoryFilters(
    rows: List<TransactionListItem>,
    searchQuery: String,
    filter: HistoryFilter,
    selectedCategory: String?,
    dateRange: HistoryDateRange,
    referenceMillis: Long
): List<TransactionListItem> {
    val trimmedQuery = searchQuery.trim()
    val trimmedCategory = selectedCategory?.trim()?.takeIf { it.isNotEmpty() }
    val dateBounds = dateRange.bounds(referenceMillis)

    return rows.filter { item ->
        val matchesFilter = when (filter) {
            HistoryFilter.ALL -> true
            HistoryFilter.INCOME -> item.transaction.type == TransactionType.INCOME
            HistoryFilter.EXPENSE -> item.transaction.type == TransactionType.EXPENSE
            HistoryFilter.PROJECTED -> item.isProjected
        }
        val matchesCategory = trimmedCategory == null ||
            item.transaction.category.trim().equals(trimmedCategory, ignoreCase = true)
        val matchesDateRange = dateBounds == null ||
            (item.transaction.timestamp >= dateBounds.first &&
                item.transaction.timestamp < dateBounds.second)
        val matchesQuery = trimmedQuery.isEmpty() ||
            item.transaction.category.contains(trimmedQuery, ignoreCase = true) ||
            item.transaction.description.contains(trimmedQuery, ignoreCase = true)
        matchesFilter && matchesCategory && matchesDateRange && matchesQuery
    }
}

internal fun countActiveHistoryFilters(
    searchQuery: String,
    selectedFilter: HistoryFilter,
    selectedCategory: String?,
    selectedDateRange: HistoryDateRange
): Int = listOf(
    searchQuery.isNotBlank(),
    selectedFilter != HistoryFilter.ALL,
    !selectedCategory.isNullOrBlank(),
    selectedDateRange != HistoryDateRange.ALL
).count { it }

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModel(
    private val repository: TransactionRepository,
    private val recurringRepository: RecurringTransactionRepository,
    private val referenceMillis: Long = System.currentTimeMillis()
) : ViewModel() {

    private val _selectedPeriod = MutableStateFlow(currentMonth(referenceMillis))
    val selectedPeriod: StateFlow<MonthPeriod> = _selectedPeriod.asStateFlow()
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()
    private val _selectedFilter = MutableStateFlow(HistoryFilter.ALL)
    val selectedFilter: StateFlow<HistoryFilter> = _selectedFilter.asStateFlow()
    private val _selectedCategory = MutableStateFlow<String?>(null)
    val selectedCategory: StateFlow<String?> = _selectedCategory.asStateFlow()
    private val _selectedDateRange = MutableStateFlow(HistoryDateRange.ALL)
    val selectedDateRange: StateFlow<HistoryDateRange> = _selectedDateRange.asStateFlow()
    private val allHistoryLimit = MutableStateFlow(INITIAL_HISTORY_LIMIT)
    private val loadedAllHistoryCount = MutableStateFlow(0)

    val canLoadMore: StateFlow<Boolean> = combine(
        _selectedPeriod,
        _selectedDateRange,
        allHistoryLimit,
        loadedAllHistoryCount
    ) { period, dateRange, limit, loadedCount ->
        dateRange == HistoryDateRange.ALL && period == MonthPeriod.GERAL && loadedCount >= limit
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private val rowsFlow = combine(_selectedPeriod, _selectedDateRange) { period, dateRange ->
        period to dateRange
    }
        .flatMapLatest { (period, dateRange) ->
            val quickBounds = dateRange.bounds(referenceMillis)
            if (quickBounds != null) {
                repository.observeMonthRows(quickBounds.first, quickBounds.second)
            } else if (period == MonthPeriod.GERAL) {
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

    val availableCategories: StateFlow<List<String>> =
        combine(rowsFlow, _selectedCategory) { rows, selectedCategory ->
            extractAvailableCategories(rows, selectedCategory)
        }
            .catch { emit(emptyList()) }
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val uiState: StateFlow<UiState<Map<String, List<TransactionListItem>>>> =
        combine(
            rowsFlow,
            _searchQuery,
            _selectedFilter,
            _selectedCategory,
            _selectedDateRange
        ) { rows, query, filter, category, dateRange ->
            val filtered = applyHistoryFilters(
                rows = rows,
                searchQuery = query,
                filter = filter,
                selectedCategory = category,
                dateRange = dateRange,
                referenceMillis = referenceMillis
            )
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
        if (_selectedDateRange.value != HistoryDateRange.ALL) {
            _selectedDateRange.value = HistoryDateRange.ALL
        }
    }

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
    }

    fun selectFilter(filter: HistoryFilter) {
        _selectedFilter.value = filter
    }

    fun selectCategory(category: String?) {
        val normalized = category?.trim()?.takeIf { it.isNotEmpty() }
        _selectedCategory.update { current ->
            if (normalized != null &&
                current != null &&
                current.equals(normalized, ignoreCase = true)
            ) {
                null
            } else {
                normalized
            }
        }
    }

    fun selectDateRange(dateRange: HistoryDateRange) {
        _selectedDateRange.value = dateRange
    }

    fun clearFilters() {
        _searchQuery.value = ""
        _selectedFilter.value = HistoryFilter.ALL
        _selectedCategory.value = null
        _selectedDateRange.value = HistoryDateRange.ALL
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
