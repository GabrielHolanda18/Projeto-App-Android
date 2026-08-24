# PLANO DE IMPLEMENTAÇÃO — Fase 9: Resumo Financeiro com Previsões (Confirmed + Predicted)

> Estado atual (verificado): `DashboardViewModel` já calcula `projectedIncome/projectedExpense`, mas `DashboardScreen.kt:76` chama `SummaryCards(income = data.income, expense = data.expense)` — **ignorando as projeções** (mês futuro mostra 0). O botão "Confirmar" (`HistoryRoute.kt:39-43`) só exibe snackbar — **não materializa**. `RecurringTransactionRepository.materialize(...)` já existe. `TransactionRepository.observeMonthRows(start, end)` (fonte mesclada real+previsto) já existe e é usado pelo Histórico.
> Objetivo: usar `observeMonthRows` como **fonte única** para Dashboard e Histórico, expor o breakdown `confirmado + previsto` nos cards e ligar o "Confirmar" à materialização real.

## Arquivos-alvo

| Arquivo | Ação |
|---|---|
| `features/dashboard/DashboardData.kt` | Adicionar `totalIncome`, `totalExpense`, `projectedNet` |
| `features/dashboard/DashboardViewModel.kt` | Refatorar para `observeMonthRows` (fonte única) |
| `features/dashboard/SummaryCards.kt` | Cards com breakdown confirmado+previsto e saldo projetado |
| `features/dashboard/DashboardScreen.kt` | Passar `DashboardData` completo; donut com totais projetados |
| `domain/repository/RecurringTransactionRepository.kt` | Adicionar `materializeProjection(recurringId, timestamp)` |
| `data/repository/RecurringTransactionRepositoryImpl.kt` | Implementar `materializeProjection` (atômico) |
| `features/history/HistoryViewModel.kt` | Adicionar `confirmProjection(item)` |
| `features/history/HistoryRoute.kt` | Ligar "Confirmar" à materialização real |

---

# 1. REFACTOR CASH FLOW / SUMMARY CALCULATION (ViewModel Logic)

## 1.1 Modelo de dados do resumo

**Comando:** substitua `DashboardData.kt`:

```kotlin
package br.com.comercio.presentation.ui.features.dashboard

import java.math.BigDecimal

data class DashboardSlice(
    val categoryKey: String,
    val value: BigDecimal,
    val fraction: Float
)

data class DashboardData(
    // CONFIRMADO (linhas reais do banco)
    val income: BigDecimal,
    val expense: BigDecimal,
    // PREVISTO (projeções de recorrências ativas)
    val projectedIncome: BigDecimal,
    val projectedExpense: BigDecimal,
    // TOTAIS do mês (confirmado + previsto) — usados pela UI
    val totalIncome: BigDecimal,
    val totalExpense: BigDecimal,
    // Saldo projetado (total entradas - total saídas)
    val projectedNet: BigDecimal,
    // Despesas por categoria (reais + previstas) p/ donut e top lista
    val slices: List<DashboardSlice>
)
```

## 1.2 ViewModel — fonte única mesclada

**Comando:** substitua `DashboardViewModel.kt` (mantenha `selectPeriod`, `currentMonth`, `Factory`):

```kotlin
package br.com.comercio.presentation.ui.features.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import br.com.comercio.data.local.database.dao.CategoryTotal
import br.com.comercio.data.model.TransactionType
import br.com.comercio.data.repository.RepositoryProvider
import br.com.comercio.domain.model.TransactionListItem
import br.com.comercio.domain.repository.RecurringTransactionRepository
import br.com.comercio.domain.repository.TransactionRepository
import br.com.comercio.presentation.ui.common.MonthPeriod
import br.com.comercio.presentation.ui.common.UiState
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Calendar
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
    private val repository: TransactionRepository,
    private val recurringRepository: RecurringTransactionRepository
) : ViewModel() {

    private val referenceMillis = System.currentTimeMillis()

    private val _selectedPeriod = MutableStateFlow(currentMonth(referenceMillis))
    val selectedPeriod: StateFlow<MonthPeriod> = _selectedPeriod.asStateFlow()

    val uiState: StateFlow<UiState<DashboardData>> =
        _selectedPeriod.flatMapLatest { period ->
            if (period == MonthPeriod.GERAL) {
                // GERAL = histórico real de todos os tempos (sem projeção)
                val start = periodBounds(period).first
                val end = periodBounds(period).second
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
                // Mês específico = MESMA fonte do Histórico (observeMonthRows):
                // resumo e lista ficam sempre sincronizados (UDF).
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

    /**
     * Agregador puro a partir das linhas mescladas (real + previsto).
     * As fatias incluem despesas reais E previstas para donut/top lista
     * refletirem o total do mês.
     */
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

    // Sobrecarga para GERAL (agregados SQL): projeções zeradas por definição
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
                DashboardViewModel(
                    repository = RepositoryProvider.provideTransactionRepository(context),
                    recurringRepository = RepositoryProvider.provideRecurringTransactionRepository(context)
                )
            }
        }
    }
}
```

---

# 2. STATE UPDATE AND DATA FLOW (UI dos cards)

## 2.1 SummaryCards com breakdown confirmado+previsto

**Comando:** substitua `SummaryCards.kt`:

```kotlin
package br.com.comercio.presentation.ui.features.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.com.comercio.presentation.theme.ExpenseText
import br.com.comercio.presentation.theme.IncomeText
import br.com.comercio.presentation.ui.common.formatCurrency
import java.math.BigDecimal

@Composable
fun SummaryCards(data: DashboardData) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SummaryCard(
            label = "Entrada",
            total = data.totalIncome,
            confirmed = data.income,
            predicted = data.projectedIncome,
            color = IncomeText,
            modifier = Modifier.weight(1f)
        )
        SummaryCard(
            label = "Saída",
            total = data.totalExpense,
            confirmed = data.expense,
            predicted = data.projectedExpense,
            color = ExpenseText,
            modifier = Modifier.weight(1f)
        )
    }

    // Saldo projetado do mês (o "quanto preciso reservar")
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Saldo projetado do mês",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Text(
                text = formatCurrency(data.projectedNet),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = if (data.projectedNet.signum() >= 0) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    ExpenseText
                },
                modifier = Modifier.padding(top = 4.dp)
            )
            Text(
                text = "Inclui ${formatCurrency(data.projectedIncome)} previsto de entradas " +
                    "e ${formatCurrency(data.projectedExpense)} previsto de saídas",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
private fun SummaryCard(
    label: String,
    total: BigDecimal,
    confirmed: BigDecimal,
    predicted: BigDecimal,
    color: Color,
    modifier: Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .background(color = color, shape = CircleShape)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
            Text(
                text = formatCurrency(total),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = color,
                modifier = Modifier.padding(top = 8.dp)
            )
            // Breakdown: "R$ 0,00 confirmado + R$ 220,00 previsto"
            Text(
                text = "${formatCurrency(confirmed)} confirmado + " +
                    "${formatCurrency(predicted)} previsto",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}
```

## 2.2 DashboardScreen usando os totais projetados

**Comando:** em `DashboardScreen.kt`, atualize o `DashboardContent`:

```kotlin
SummaryCards(data = data)
DonutChart(net = data.projectedNet, slices = reachSlices(data.totalIncome, data.totalExpense))
TopExpensesList(
    categories = data.slices.mapIndexed { index, slice ->
        CategoryTotal(slice.categoryKey, slice.value) to
            DonutColors[index % DonutColors.size]
    }
)
```

> Trocar de mês (Jul, Ago, Set, Out) altera `_selectedPeriod` → `flatMapLatest` re-avalia `observeMonthRows` com o novo intervalo → cards e lista atualizam na mesma emissão. `distinctUntilChanged()` evita recomposição redundante.

---

# 3. AUTOMATIC CONVERSION UPON CLICKING "CONFIRM"

## 3.1 Repositório — materialização encapsulada

**Comando:** em `domain/repository/RecurringTransactionRepository.kt`, adicione:

```kotlin
suspend fun materializeProjection(recurringId: String, timestamp: Long): Boolean
```

**Comando:** em `data/repository/RecurringTransactionRepositoryImpl.kt`, adicione:

```kotlin
override suspend fun materializeProjection(
    recurringId: String,
    timestamp: Long
): Boolean = withContext(Dispatchers.IO) {
    val calendar = java.util.Calendar.getInstance().apply { timeInMillis = timestamp }
    val entity = recurringDao.getById(recurringId) ?: return@withContext false
    val periodKey = RecurringPeriodKey.forTimestamp(entity.frequency, calendar)

    // INSERT real + markProcessed em UMA transação Room.
    // Ao marcar o período como processado, a projeção some da lista
    // no mesmo instante em que a linha real entra.
    val processed = database.withTransaction {
        if (!entity.active || entity.lastProcessedPeriodKey == periodKey) {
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
    if (processed) TransactionInvalidation.signal()
    processed
}
```

Adicione o import: `br.com.comercio.domain.recurring.RecurringPeriodKey`.

## 3.2 ViewModel do Histórico — confirmar projeção

**Comando:** em `HistoryViewModel.kt`, adicione:

```kotlin
suspend fun confirmProjection(item: TransactionListItem) {
    val recurringId = item.recurringId ?: return
    withContext(Dispatchers.IO) {
        recurringRepository.materializeProjection(
            recurringId = recurringId,
            timestamp = item.transaction.timestamp
        )
    }
}
```

## 3.3 Route — ligar o botão

**Comando:** em `HistoryRoute.kt`, substitua o callback `onConfirmProjection`:

```kotlin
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
```

Adicione o import: `kotlinx.coroutines.CancellationException`.

---

# 4. UNIDIRECTIONAL DATA FLOW (como tudo sincroniza sozinho)

1. **Mutação única:** "Confirmar" chama `materializeProjection` (INSERT + `markProcessed` atômico).
2. **Invalidation reativa:** o INSERT em `transactions` invalida o Room → `observeBetween` re-emite → `observeMonthRows` recalcula a lista mesclada → Histórico troca o item para "real" e o Dashboard move o valor de `projectedExpense` para `expense` — **na mesma emissão**, sem nenhuma chamada manual.
3. **Projeção some:** `markProcessed` atualiza `lastProcessedPeriodKey` → `RecurringProjection` pula o período → nenhuma duplicata (item real + item previsto nunca coexistem).
4. **Fonte única:** Dashboard (mês específico) e Histórico leem o MESMO `observeMonthRows` — impossível dessincronizar resumo e lista.
5. **Performance:** toda a cadeia roda em `Dispatchers.Default` (`flowOn`), com `distinctUntilChanged` e `SharingStarted.WhileSubscribed` — zero trabalho na Main Thread.

---

## Verificação pós-implementação

1. Compilar: `gradlew.bat :app:assembleDebug`; testes: `gradlew.bat :app:testDebugUnitTest`.
2. Manual: navegar para SET/OUT no Dashboard com assinatura ativa → cards mostram "Saída: R$ X (R$ 0 confirmado + R$ X previsto)" e "Saldo projetado do mês" negativo/positivo coerente.
3. Histórico em SET → clicar "Confirmar" no item previsto → item vira real, snackbar "Pagamento confirmado".
4. Voltar ao Dashboard (mesmo mês) → `Saída` mostra o valor como confirmado e previsto cai a zero — sem duplicar.
