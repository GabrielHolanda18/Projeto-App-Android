# PLANO DE IMPLEMENTAÇÃO — Fase 8: Projeção Visual de Recorrências (Forecast por Mês)

> Pivô de arquitetura: as recorrências deixam de ser "invisíveis até o dia do vencimento" e passam a ser **projetadas** como itens previstos no mês selecionado. O Worker deixa de ser o responsável pela VISIBILIDADE e passa a ser apenas o mecanismo de **materialização** (INSERT real) no dia do vencimento.
> Estado atual (verificado): `HistoryViewModel` observa `observeAll()` sem seletor de mês; `DashboardViewModel` tem abas `MonthPeriod` (JAN..DEZ + GERAL) usando agregados SQL; `RecurringTransactionDao` tem `observeAll()` (Flow) e `getActive()` (suspend); `RecurringTransactionRepositoryImpl.processDue` faz INSERT + `markProcessed` atômico; `TransactionInvalidation.signal()` dispara `tryEmit` para refresh reativo.

## Arquivos-alvo

| Arquivo | Ação |
|---|---|
| `domain/model/TransactionListItem.kt` | **Novo** — modelo da linha de UI (real/previsto) |
| `domain/recurring/RecurringProjection.kt` | **Novo** — engine puro de projeção (testável) |
| `data/local/database/dao/RecurringTransactionDao.kt` | Adicionar `observeActive()` (Flow) |
| `domain/repository/RecurringTransactionRepository.kt` | Adicionar `observeActive()` + `materialize()` |
| `data/repository/RecurringTransactionRepositoryImpl.kt` | Implementar os dois métodos |
| `domain/repository/TransactionRepository.kt` | Adicionar `observeMonthRows(start, end)` |
| `data/repository/TransactionRepositoryImpl.kt` | Merge reativo real + projeções |
| `data/repository/RepositoryProvider.kt` | Passar `recurringDao` ao impl |
| `features/history/HistoryViewModel.kt` | Seletor de mês + fluxo mesclado |
| `features/history/HistoryScreen.kt` | Abas de mês + lista mesclada |
| `features/history/TransactionListUI.kt` | Diferenciação visual (alpha + tag) |
| `features/history/HistoryRoute.kt` | Callback "Confirmar pagamento" |
| `features/dashboard/DashboardViewModel.kt` | *(Recomendado)* totais do mês com projeção |

---

# 1. REFACTOR VIEWMODEL / REPOSITORY FLOW (Merged List)

## 1.1 Modelo da linha de UI

**Comando:** crie `domain/model/TransactionListItem.kt`:

```kotlin
package br.com.comercio.domain.model

import br.com.comercio.data.model.TransactionEntity

/**
 * Linha única da lista de transações de um mês.
 * isProjected = true  -> item virtual gerado por recorrência (ainda não pago)
 * isProjected = false -> transação real salva no banco
 */
data class TransactionListItem(
    val transaction: TransactionEntity,
    val isProjected: Boolean = false,
    val recurringId: String? = null
)
```

## 1.2 Engine de projeção (objeto puro — sem Context, sem SQL)

**Comando:** crie `domain/recurring/RecurringProjection.kt`:

```kotlin
package br.com.comercio.domain.recurring

import br.com.comercio.data.model.RecurringFrequency
import br.com.comercio.data.model.RecurringTransactionEntity
import br.com.comercio.data.model.TransactionEntity
import java.util.Calendar
import java.util.Locale

/**
 * Gera transações VIRTUAIS (projeção) de uma recorrência para o mês [start, end).
 * Regras:
 *  - Só projeta ocorrências de hoje em diante (nunca datas passadas).
 *  - Pula períodos já materializados (lastProcessedPeriodKey == periodKey),
 *    evitando duplicar a linha quando o Worker fizer o INSERT real.
 *  - ANNUAL só projeta no mês de vencimento (dueMonth).
 */
object RecurringProjection {

    fun project(
        recurring: RecurringTransactionEntity,
        start: Long,
        end: Long,
        today: Calendar
    ): List<TransactionEntity> {
        val todayMidnight = Calendar.getInstance().apply {
            timeInMillis = today.timeInMillis
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val result = mutableListOf<TransactionEntity>()

        when (recurring.frequency) {
            RecurringFrequency.MONTHLY, RecurringFrequency.ANNUAL -> {
                val monthCursor = Calendar.getInstance().apply { timeInMillis = start }
                val month = monthCursor.get(Calendar.MONTH) + 1
                if (recurring.frequency == RecurringFrequency.ANNUAL &&
                    recurring.dueMonth != month
                ) return emptyList()

                val targetDay = minOf(
                    recurring.dueDay,
                    monthCursor.getActualMaximum(Calendar.DAY_OF_MONTH)
                )
                val occurrence = Calendar.getInstance().apply {
                    timeInMillis = start
                    set(Calendar.DAY_OF_MONTH, targetDay)
                    set(Calendar.HOUR_OF_DAY, 12) // meio-dia: imune a DST
                    set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                if (occurrence.timeInMillis !in start until end) return emptyList()
                if (occurrence.timeInMillis < todayMidnight.timeInMillis) return emptyList()

                val periodKey = periodKey(recurring.frequency, occurrence)
                if (recurring.lastProcessedPeriodKey == periodKey) return emptyList()

                result += projectedTransaction(recurring, occurrence)
            }

            RecurringFrequency.WEEKLY -> {
                val maxDays = Calendar.getInstance().apply { timeInMillis = start }
                    .getActualMaximum(Calendar.DAY_OF_MONTH)
                for (day in 1..maxDays) {
                    val occurrence = Calendar.getInstance().apply {
                        timeInMillis = start
                        set(Calendar.DAY_OF_MONTH, day)
                        set(Calendar.HOUR_OF_DAY, 12)
                        set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    if (occurrence.timeInMillis >= end) break
                    if (occurrence.get(Calendar.DAY_OF_WEEK) != recurring.dueDay) continue
                    if (occurrence.timeInMillis < todayMidnight.timeInMillis) continue
                    if (recurring.lastProcessedPeriodKey ==
                        periodKey(recurring.frequency, occurrence)
                    ) continue
                    result += projectedTransaction(recurring, occurrence)
                }
            }
        }
        return result
    }

    private fun projectedTransaction(
        recurring: RecurringTransactionEntity,
        occurrence: Calendar
    ): TransactionEntity = TransactionEntity(
        id = "projected:${recurring.id}:${occurrence.timeInMillis}",
        type = recurring.type,
        amount = recurring.amount,
        category = recurring.category,
        timestamp = occurrence.timeInMillis,
        description = "${recurring.name} (recorrência automática)",
        recurringTransactionId = recurring.id
    )

    // Deve permanecer idêntico ao formato de background/RecurringDueDate.periodKeyFor
    private fun periodKey(frequency: RecurringFrequency, calendar: Calendar): String {
        val year = calendar.get(Calendar.YEAR)
        return when (frequency) {
            RecurringFrequency.MONTHLY ->
                String.format(Locale.US, "%04d-%02d", year, calendar.get(Calendar.MONTH) + 1)
            RecurringFrequency.WEEKLY ->
                String.format(Locale.US, "%04d-W%02d", year, calendar.get(Calendar.WEEK_OF_YEAR))
            RecurringFrequency.ANNUAL -> String.format(Locale.US, "%04d", year)
        }
    }
}
```

## 1.3 DAO — fluxo reativo de recorrências ativas

**Comando:** em `RecurringTransactionDao.kt`, adicione:

```kotlin
@Query("SELECT * FROM recurring_transactions WHERE active = 1")
abstract fun observeActive(): Flow<List<RecurringTransactionEntity>>
```

**Comando:** em `domain/repository/RecurringTransactionRepository.kt`, adicione:

```kotlin
fun observeActive(): Flow<List<RecurringTransactionEntity>>

suspend fun materialize(recurringId: String, timestamp: Long, periodKey: String): Boolean
```

**Comando:** em `RecurringTransactionRepositoryImpl.kt`, adicione:

```kotlin
override fun observeActive(): Flow<List<RecurringTransactionEntity>> = recurringDao.observeActive()

override suspend fun materialize(
    recurringId: String,
    timestamp: Long,
    periodKey: String
): Boolean = withContext(Dispatchers.IO) {
    val inserted = database.withTransaction {
        val entity = recurringDao.getById(recurringId)
        if (entity == null || !entity.active || entity.lastProcessedPeriodKey == periodKey) {
            false
        } else {
            transactionDao.insert(
                TransactionEntity.create(
                    type = entity.type,
                    amount = entity.amount,
                    category = entity.category,
                    timestamp = timestamp,
                    description = "${entity.name} (recorrência automática)",
                    recurringTransactionId = entity.id
                )
            )
            recurringDao.markProcessed(entity.id, periodKey, System.currentTimeMillis())
            true
        }
    }
    if (inserted) TransactionInvalidation.signal()
    inserted
}
```

## 1.4 Repository — merge reativo do mês

**Comando:** em `domain/repository/TransactionRepository.kt`, adicione:

```kotlin
fun observeMonthRows(start: Long, end: Long): Flow<List<TransactionListItem>>
```

**Comando:** em `TransactionRepositoryImpl.kt`:
1. Adicione o campo `recurringDao` ao construtor:
```kotlin
class TransactionRepositoryImpl(
    private val transactionDao: TransactionDao,
    private val transactionReportDao: TransactionReportDao,
    private val recurringDao: RecurringTransactionDao
) : TransactionRepository {
```
2. Implemente o merge (real + projeções), sempre fora da Main:
```kotlin
override fun observeMonthRows(start: Long, end: Long): Flow<List<TransactionListItem>> =
    combine(
        transactionDao.observeBetween(start, end),
        recurringDao.observeActive()
    ) { realTransactions, recurring ->
        val today = Calendar.getInstance()
        val realRows = realTransactions.map { TransactionListItem(it, isProjected = false) }
        val projectedRows = recurring.flatMap { rec ->
            RecurringProjection.project(rec, start, end, today)
                .map { projected -> TransactionListItem(projected, isProjected = true, rec.id) }
        }
        (realRows + projectedRows).sortedByDescending { it.transaction.timestamp }
    }.flowOn(Dispatchers.Default)
```

**Comando:** em `RepositoryProvider.kt`, atualize a criação:
```kotlin
fun provideTransactionRepository(context: Context): TransactionRepository {
    val database = AppDatabase.getInstance(context.applicationContext)
    return TransactionRepositoryImpl(
        transactionDao = database.transactionDao(),
        transactionReportDao = database.transactionReportDao(),
        recurringDao = database.recurringTransactionDao()
    )
}
```

> **Por que funciona em tempo real:** `observeBetween` é Flow do Room (re-emite a cada INSERT real) e `observeActive` re-emite a cada mudança em recorrências. O `combine` recalcula a lista mesclada automaticamente — trocar de mês (novo `start/end`) e salvar transações atualizam a UI sem nenhuma chamada manual.

---

# 2. UI VISUAL DIFFERENTIATION (Active vs. Predicted)

## 2.1 ViewModel com seletor de mês

**Comando:** substitua `HistoryViewModel.kt`:

```kotlin
package br.com.comercio.presentation.ui.features.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import br.com.comercio.data.repository.RepositoryProvider
import br.com.comercio.domain.model.TransactionListItem
import br.com.comercio.domain.repository.RecurringTransactionRepository
import br.com.comercio.domain.repository.TransactionRepository
import br.com.comercio.presentation.ui.common.MonthPeriod
import br.com.comercio.presentation.ui.common.UiState
import java.util.Calendar
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModel(
    private val repository: TransactionRepository,
    private val recurringRepository: RecurringTransactionRepository
) : ViewModel() {

    private val referenceMillis = System.currentTimeMillis()

    private val _selectedPeriod = MutableStateFlow(currentMonth(referenceMillis))
    val selectedPeriod: StateFlow<MonthPeriod> = _selectedPeriod.asStateFlow()

    val uiState: StateFlow<UiState<List<TransactionListItem>>> =
        _selectedPeriod.flatMapLatest { period ->
            if (period == MonthPeriod.GERAL) {
                repository.observeAll().map { rows ->
                    rows.map { TransactionListItem(it, isProjected = false) }
                }
            } else {
                val bounds = period.bounds(referenceMillis)
                    ?: (0L to Long.MAX_VALUE)
                repository.observeMonthRows(bounds.first, bounds.second)
            }
        }
            .map<List<TransactionListItem>, UiState<List<TransactionListItem>>> {
                UiState.Success(it)
            }
            .catch { emit(UiState.Error(it.message ?: "Falha ao carregar o histórico.", it)) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState.Loading)

    fun selectPeriod(period: MonthPeriod) {
        _selectedPeriod.value = period
    }

    suspend fun deleteById(id: String) {
        repository.deleteById(id)
    }

    suspend fun confirmProjection(item: TransactionListItem) {
        val recurringId = item.recurringId ?: return
        recurringRepository.materialize(
            recurringId = recurringId,
            timestamp = item.transaction.timestamp,
            periodKey = RecurringPeriodKey.forTimestamp(
                item.transaction.timestamp,
                recurringFrequency(item)
            )
        )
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
                HistoryViewModel(
                    repository = RepositoryProvider.provideTransactionRepository(context),
                    recurringRepository = RepositoryProvider.provideRecurringTransactionRepository(context)
                )
            }
        }
    }
}
```

> Para manter o plano autocontido, mova o cálculo de `periodKey` para um helper compartilhado `RecurringPeriodKey` (objeto puro em `domain/recurring/`) usado tanto por `RecurringProjection` quanto por `RecurringDueDate`/Worker — evita divergência de formato. Se preferir não refatorar agora, duplique o formatter localmente com o comentário "manter em sincronia".

## 2.2 Tela com abas de mês + lista mesclada

**Comando:** em `HistoryScreen.kt`:
1. Altere os tipos para `UiState<List<TransactionListItem>>`.
2. Adicione `selectedIndex: Int` e `onPeriodSelected: (MonthPeriod) -> Unit` aos parâmetros.
3. Reuse o `PeriodTabRow` do dashboard (import `br.com.comercio.presentation.ui.features.dashboard.PeriodTabRow`) acima da barra de busca:

```kotlin
@Composable
fun HistoryScreen(
    uiState: UiState<List<TransactionListItem>>,
    selectedIndex: Int,
    onPeriodSelected: (MonthPeriod) -> Unit,
    onEditTransaction: (String) -> Unit,
    onDeleteTransaction: (TransactionEntity) -> Unit,
    onConfirmProjection: (TransactionListItem) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var transactionToDelete by remember { mutableStateOf<TransactionEntity?>(null) }
    when (val state = uiState) {
        UiState.Loading -> LoadingView()
        is UiState.Error -> ErrorView(state.message)
        is UiState.Success -> HistoryContent(
            rows = state.data,
            query = query,
            onQueryChange = { query = it },
            selectedIndex = selectedIndex,
            onPeriodSelected = onPeriodSelected,
            onEdit = onEditTransaction,
            onDelete = { transactionToDelete = it },
            onConfirm = onConfirmProjection
        )
    }
    /* AlertDialog de exclusão: manter como está */
}

@Composable
private fun HistoryContent(
    rows: List<TransactionListItem>,
    query: String,
    onQueryChange: (String) -> Unit,
    selectedIndex: Int,
    onPeriodSelected: (MonthPeriod) -> Unit,
    onEdit: (String) -> Unit,
    onDelete: (TransactionEntity) -> Unit,
    onConfirm: (TransactionListItem) -> Unit
) {
    val term = query.trim()
    val filtered = if (term.isEmpty()) {
        rows
    } else {
        rows.filter {
            it.transaction.category.contains(term, ignoreCase = true) ||
                it.transaction.description.contains(term, ignoreCase = true)
        }
    }
    val groups = filtered.groupBy { dateKey(it.transaction.timestamp) }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PeriodTabRow(
            periods = MonthPeriod.values().toList(),
            selectedIndex = selectedIndex,
            onPeriodSelected = onPeriodSelected
        )
        SearchBarUI(value = query, onValueChange = onQueryChange)
        if (filtered.isEmpty()) {
            /* estado vazio mantido */
        } else {
            TransactionListUI(
                groups = groups,
                onEdit = onEdit,
                onDelete = onDelete,
                onConfirm = onConfirm
            )
        }
    }
}
```

## 2.3 Item da lista com diferenciação visual

**Comando:** em `TransactionListUI.kt`, troque os tipos para `TransactionListItem` e aplique o estilo:

```kotlin
@Composable
fun TransactionListUI(
    groups: Map<String, List<TransactionListItem>>,
    onEdit: (String) -> Unit,
    onDelete: (TransactionEntity) -> Unit,
    onConfirm: (TransactionListItem) -> Unit
) {
    LazyColumn {
        groups.forEach { (_, items) ->
            stickyHeader(key = "group-${items.first().transaction.timestamp}") {
                /* manter como está, usando items.first().transaction.timestamp */
            }
            items(items, key = { it.transaction.id }) { item ->
                TransactionItem(
                    item = item,
                    onEdit = { onEdit(item.transaction.id) },
                    onDelete = { onDelete(item.transaction) },
                    onConfirm = { onConfirm(item) }
                )
            }
        }
    }
}

@Composable
fun TransactionItem(
    item: TransactionListItem,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onConfirm: () -> Unit
) {
    val transaction = item.transaction
    val isIncome = transaction.type == TransactionType.INCOME
    val accent = if (isIncome) Income else Expense
    val valueColor = if (isIncome) IncomeText else ExpenseText
    val icon = categoryIcon(transaction.type, transaction.category)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            // Itens previstos: 60% de opacidade (não pagos ainda)
            .then(if (item.isProjected) Modifier.alpha(0.6f) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(color = accent, contentColor = Color.White, shape = CircleShape,
            modifier = Modifier.size(40.dp)) {
            androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                Icon(imageVector = icon, contentDescription = null)
            }
        }
        Column(modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(transaction.category, style = MaterialTheme.typography.titleSmall)
                if (item.isProjected) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = "📅 Previsto",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Text(
                text = transaction.description.ifBlank { "Sem descrição" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = signPrefix(isIncome) + " " + formatCurrency(transaction.amount),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = valueColor,
            textAlign = TextAlign.End
        )
        if (item.isProjected) {
            TextButton(onClick = onConfirm) { Text("Confirmar") }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, "Editar", Modifier.size(16.dp)) }
                IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, "Excluir", Modifier.size(16.dp)) }
            }
        }
    }
}
```

Imports novos: `androidx.compose.foundation.shape.RoundedCornerShape`, `androidx.compose.material3.TextButton`, `androidx.compose.ui.draw.alpha`, `br.com.comercio.domain.model.TransactionListItem`.

## 2.4 Route — repassar seleção de mês e confirmação

**Comando:** em `HistoryRoute.kt`:

```kotlin
val selectedPeriod by viewModel.selectedPeriod.collectAsStateWithLifecycle()

HistoryScreen(
    uiState = uiState,
    selectedIndex = selectedPeriod.ordinal,
    onPeriodSelected = viewModel::selectPeriod,
    onEditTransaction = { id -> navController.navigate("add?editId=$id") },
    onDeleteTransaction = { transaction -> /* manter como está */ },
    onConfirmProjection = { item ->
        scope.launch {
            try {
                viewModel.confirmProjection(item)
                snackbarHostState.showSnackbar("Pagamento confirmado")
            } catch (e: CancellationException) {
                throw e
            } catch (cause: Exception) {
                snackbarHostState.showSnackbar(cause.message ?: "Falha ao confirmar pagamento.")
            }
        }
    }
)
```

---

# 3. PERSISTENCE LOGIC WHEN CROSSING THE CURRENT DATE

**Regra de ouro:** projeção é só leitura. Materialização = INSERT real + `markProcessed`.

1. **Antes do dia de vencimento:** o item aparece como `📅 Previsto` (alpha 0.6) em todos os meses futuros — inclusive no mês atual se o dia ainda não chegou.
2. **No dia do vencimento (ou depois):** o `RecurringTransactionWorker` (diário) e o catch-up ao abrir o app já existentes fazem o INSERT real e setam `lastProcessedPeriodKey`. Como `RecurringProjection` **pula períodos já processados**, a projeção some no mesmo instante em que a linha real aparece — sem duplicata e sem flicker (o `combine` reage às duas tabelas).
3. **Datas passadas nunca são projetadas** (`occurrence < hoje` é descartado). Se o Worker atrasar (Doze/falha), o `Result.retry()` + catch-up cobrem; a janela entre o vencimento e a materialização é o único trade-off aceito — em troca, nenhum mês passado exibe cobrança falsa.
4. **"Confirmar Pagamento" (opção premium):** o botão `Confirmar` no item previsto chama `materialize()` — INSERT real **com o timestamp projetado** + `markProcessed` daquele período. O item troca de previsto para real instantaneamente (Flows reativos). Útil para pagar antes do vencimento ou registrar adiantado.
5. **Exclusão/edição:** itens previstos não têm Edit/Delete (são virtuais). Excluir/editar uma recorrência é feito na tela de Recorrências; ao desativar (`setActive(false)`), a projeção some automaticamente (`observeActive`).

---

# 4. ETAPA RECOMENDADA — Dashboard prevendo o orçamento

**Comando:** em `DashboardViewModel.kt`, substitua o ramo de mês específico para usar as mesmas linhas mescladas (o ramo GERAL mantém o agregado SQL):

```kotlin
val uiState: StateFlow<UiState<DashboardData>> =
    _selectedPeriod.flatMapLatest { period ->
        if (period == MonthPeriod.GERAL) {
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
        } else {
            val (start, end) = periodBounds(period)
            repository.observeMonthRows(start, end)
                .map { rows -> buildDashboardData(rows) }
        }
    }
        .map<DashboardData, UiState<DashboardData>> { UiState.Success(it) }
        .catch { emit(UiState.Error(it.message ?: "Falha ao carregar o dashboard.", it)) }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState.Loading)

private fun buildDashboardData(rows: List<TransactionListItem>): DashboardData {
    var income = BigDecimal.ZERO
    var expense = BigDecimal.ZERO
    val byCategory = linkedMapOf<String, BigDecimal>()
    rows.forEach { row ->
        when (row.transaction.type) {
            TransactionType.INCOME -> income += row.transaction.amount
            TransactionType.EXPENSE -> {
                expense += row.transaction.amount
                byCategory[row.transaction.category] =
                    (byCategory[row.transaction.category] ?: BigDecimal.ZERO) +
                        row.transaction.amount
            }
        }
    }
    val slices = buildSlices(
        byCategory.map { (key, total) -> CategoryTotal(key, total) }
    )
    return DashboardData(
        income = income,
        expense = expense,
        net = income - expense,
        slices = slices
    )
}
```

> Assim, abrir Setembro no Dashboard já soma Netflix/Spotify no total de despesas — o usuário "orça" com o cenário real do mês. Itens previstos entram na conta porque a projeção inclui todos os meses futuros.

---

# REGRAS DE PERFORMANCE

1. **Main Thread nunca toca em SQL/projeção:** `observeMonthRows` usa `combine` + `flowOn(Dispatchers.Default)`; o engine de projeção é CPU puro e limitado (máx. 31 itens por recorrência mensal).
2. **Reatividade instantânea:** nenhuma chamada manual — trocar de mês (`_selectedPeriod`) troca `start/end` via `flatMapLatest`; INSERT real ou mudança em recorrências re-emite via Room.
3. **Sem recomposição desnecessária:** `distinctUntilChanged()` nos StateFlows; `key = { it.transaction.id }` estável no `LazyColumn` (o id de projeção é determinístico: `projected:{recurringId}:{timestamp}`).
4. **Testabilidade:** `RecurringProjection` é objeto puro — teste unitário cobre: dia 29–31 em fevereiro, ANNUAL em mês errado, WEEKLY com múltiplas ocorrências, skip de períodos processados e skip de datas passadas.

---

## Verificação pós-implementação

1. Compilar: `gradlew.bat :app:assembleDebug`; testes: `gradlew.bat :app:testDebugUnitTest`.
2. Teste unitário do `RecurringProjection` (cenários acima).
3. Manual: com assinatura "Netflix" (dia 21, Mensal) cadastrada hoje (21/08):
   - Histórico em AGOSTO: dia 21 aparece real (após catch-up) ou previsto (se ainda não processado).
   - Histórico em SETEMBRO/OUTUBRO: aparece "📅 Previsto" em 21/09, 21/10 com alpha 0.6.
   - Dashboard em SETEMBRO: despesa inclui o valor da Netflix.
   - "Confirmar" no item previsto → vira transação real na hora; o previsto desaparece.
4. Mudar a data do dispositivo para o dia do vencimento → abrir o app (catch-up) → linha real criada e projeção some (sem duplicata).
