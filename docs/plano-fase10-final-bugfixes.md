# PLANO DE EXECUÇÃO FINAL — Fase 10: Limpeza de UI, Pre-fill de Edição, Cascade e Exclusão Localizada

> Estado verificado: `RecurringScreen` tem FAB "+" (bug de gesto que minimiza o app). O Editar do Histórico navega para `add?editId=$id`, mas `loadForEdit` NÃO pré-preenche os campos de recorrência (switch sempre OFF e oculto em edição). O save em edição só atualiza a transação — não propaga valor/dia para o template `recurring_transactions`. A lixeira do Histórico só aparece em itens reais; previstos não podem ser excluídos localmente. DB está na versão 2.

## Arquivos-alvo

| Arquivo | Ação |
|---|---|
| `features/recurring/RecurringScreen.kt` | Remover FAB e `onAddNew` |
| `features/recurring/RecurringRoute.kt` | Remover `onAddNew` |
| `presentation/ComercioApp.kt` | Remover rota `recurring_form` e `onAddNew` |
| `features/add/AddTransactionFormState.kt` | Adicionar `linkedRecurringId` |
| `features/add/AddTransactionViewModel.kt` | Pre-fill em `loadForEdit` + cascade no `submit` |
| `features/add/AddTransactionScreen.kt` | Mostrar toggle/opções em edição |
| `domain/repository/RecurringTransactionRepository.kt` | `updateTransactionAndTemplate` + exclusões |
| `data/repository/RecurringTransactionRepositoryImpl.kt` | Implementar os novos métodos |
| `data/model/RecurringExclusionEntity.kt` | **Novo** — registro de exclusão localizada |
| `data/local/database/dao/RecurringExclusionDao.kt` | **Novo** — DAO |
| `data/local/database/AppDatabase.kt` | Versão 3 + `MIGRATION_2_3` + DAO |
| `data/repository/RepositoryProvider.kt` | Injetar `exclusionDao` |
| `data/repository/TransactionRepositoryImpl.kt` | `observeMonthRows` com exclusões |
| `domain/recurring/RecurringProjection.kt` | Param `excludedPeriodKeys` |
| `features/history/HistoryViewModel.kt` | `deleteItem(item)` (real vs previsto) |
| `features/history/HistoryScreen.kt` / `HistoryRoute.kt` | Callback por `TransactionListItem` |
| `features/history/TransactionListUI.kt` | Lixeira para itens previstos |

---

# 1. CLEAN UP THE RECURRENCES SCREEN LAYOUT

**Comando 1.1** — substitua `RecurringScreen.kt` (remove `Scaffold`/FAB, `onAddNew` e os imports `FloatingActionButton`, `Icons.Filled.Add`, `Scaffold`, `Icon`):

```kotlin
package br.com.comercio.presentation.ui.features.recurring

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import br.com.comercio.data.model.RecurringTransactionEntity
import br.com.comercio.presentation.ui.features.recurring.components.RecurringItemCard

@Composable
fun RecurringScreen(
    items: List<RecurringTransactionEntity>,
    onToggleActive: (String, Boolean) -> Unit,
    onDelete: (String) -> Unit
) {
    var deleteTarget by remember { mutableStateOf<RecurringTransactionEntity?>(null) }

    if (items.isEmpty()) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text("Nenhuma recorrência cadastrada", style = MaterialTheme.typography.bodyLarge)
        }
    } else {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp)
        ) {
            items(items, key = { it.id }) { item ->
                RecurringItemCard(
                    item = item,
                    onToggleActive = { onToggleActive(item.id, !item.active) },
                    onDelete = { deleteTarget = item }
                )
            }
        }
    }

    deleteTarget?.let { item ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Excluir recorrência") },
            text = { Text("Deseja excluir \"${item.name}\"? Transações já geradas serão preservadas.") },
            confirmButton = {
                TextButton(onClick = {
                    onDelete(item.id)
                    deleteTarget = null
                }) { Text("Excluir") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancelar") }
            }
        )
    }
}
```

**Comando 1.2** — em `RecurringRoute.kt`, remova o parâmetro `onAddNew`:

```kotlin
@Composable
fun RecurringRoute(
    snackbarHostState: androidx.compose.material3.SnackbarHostState,
    viewModel: RecurringListViewModel = viewModel(factory = RecurringListViewModel.Factory)
) {
    val items by viewModel.items.collectAsStateWithLifecycle()

    RecurringScreen(
        items = items,
        onToggleActive = viewModel::toggleActive,
        onDelete = viewModel::delete
    )
}
```

**Comando 1.3** — em `ComercioApp.kt`:
1. Remova o import `RecurringFormRoute`.
2. Substitua o bloco `composable(RECURRING_ROUTE)` por:

```kotlin
composable(RECURRING_ROUTE) {
    RecurringRoute(
        snackbarHostState = snackbarHostState
    )
}
```

3. **Remova** o bloco `composable("recurring_form") { ... }` — cadastro exclusivo pelo formulário central (aba "Adicionar" + switch). Os arquivos `RecurringFormRoute/Screen/ViewModel/State/Validator` ficam órfãos; mantenha-os (inofensivos) ou delete-os se preferir.

---

# 2. FIX THE "EDITAR" ROUTE & CONDITIONAL PRE-FILL

A rota `add?editId=$id` já aponta para o formulário premium (`AddTransactionScreen`). Implemente o **pre-fill condicional**.

**Comando 2.1** — em `AddTransactionFormState.kt`, adicione o campo:

```kotlin
val linkedRecurringId: String? = null
```

**Comando 2.2** — em `AddTransactionViewModel.kt`, substitua `loadForEdit`:

```kotlin
fun loadForEdit(id: String) {
    _formState.update { it.copy(editingId = id) }
    viewModelScope.launch {
        try {
            val existing = repository.getById(id)
            if (existing == null) {
                _uiState.value = AddTransactionUiState.SaveError(
                    message = "Lançamento não encontrado."
                )
                return@launch
            }
            // Pre-fill condicional: item originado de assinatura -> switch ON
            // com frequência e dia do template; item avulso -> switch OFF.
            val template = existing.recurringTransactionId
                ?.let { recurringRepository.getById(it) }

            _formState.value = AddTransactionFormState(
                type = existing.type,
                amountText = existing.amount.toPlainString(),
                categoryText = existing.category,
                descriptionText = existing.description,
                editingId = existing.id,
                isRecurring = template != null,
                frequency = template?.frequency ?: RecurringFrequency.MONTHLY,
                dueDay = template?.dueDay ?: 1,
                dueMonth = template?.dueMonth,
                linkedRecurringId = template?.id
            )
        } catch (e: CancellationException) {
            throw e
        } catch (cause: Exception) {
            _uiState.value = AddTransactionUiState.SaveError(
                message = cause.message ?: "Falha ao carregar o lançamento.",
                cause = cause
            )
        }
    }
}
```

**Comando 2.3** — em `AddTransactionScreen.kt`:
1. **Remova** o wrapper `if (!isEditing)` ao redor do `RecurringToggle` — o switch deve aparecer também em edição (estado = pre-fill).
2. Altere o `AnimatedVisibility` para `visible = formState.isRecurring` (sem `&& !isEditing`).
3. Dentro do bloco expandido, mantenha os chips só na criação:

```kotlin
if (!isEditing) {
    ServicePresetChips(
        onPresetSelected = onPresetSelected,
        enabled = !saving
    )
}
```

---

# 3. CASCADE RECURRING ADJUSTMENTS (Future Months Price Rejustment)

**Comando 3.1** — em `domain/repository/RecurringTransactionRepository.kt`, adicione:

```kotlin
suspend fun updateTransactionAndTemplate(
    transaction: TransactionEntity,
    template: RecurringTransactionEntity
)
```

**Comando 3.2** — em `RecurringTransactionRepositoryImpl.kt`, implemente (atômico: linha do mês + template global que gera setembro, outubro...):

```kotlin
override suspend fun updateTransactionAndTemplate(
    transaction: TransactionEntity,
    template: RecurringTransactionEntity
) = withContext(Dispatchers.IO) {
    database.withTransaction {
        transactionDao.update(transaction)
        recurringDao.update(template)
    }
    TransactionInvalidation.signal()
}
```

**Comando 3.3** — em `AddTransactionViewModel.submit()`, substitua o ramo de edição por:

```kotlin
if (editingId != null) {
    val existing = repository.getById(editingId)
        ?: error("Lançamento não encontrado.")
    val updated = existing.copy(
        type = validated.type,
        amount = validated.amount,
        category = validated.category,
        description = validated.description
    )

    val linkedId = form.linkedRecurringId ?: existing.recurringTransactionId

    if (form.isRecurring && linkedId != null) {
        // CASCADE: atualiza a linha do mês E o template (futuros meses)
        val template = recurringRepository.getById(linkedId)
            ?: error("Assinatura vinculada não encontrada.")
        recurringRepository.updateTransactionAndTemplate(
            transaction = updated,
            template = template.copy(
                name = validated.description.ifBlank { validated.category },
                amount = validated.amount,
                category = validated.category,
                type = validated.type,
                dueDay = form.dueDay,
                dueMonth = form.dueMonth
            )
        )
    } else if (form.isRecurring && linkedId == null) {
        // Item avulso passou a ser assinatura agora
        repository.update(updated)
        recurringRepository.insert(
            RecurringTransactionEntity.create(
                name = validated.description.ifBlank { validated.category },
                amount = validated.amount,
                dueDay = form.dueDay,
                category = validated.category,
                type = validated.type,
                frequency = form.frequency,
                dueMonth = form.dueMonth
            )
        )
    } else {
        // Assinatura desligada ou item avulso comum
        repository.update(updated)
    }
}
```

> Regra: mudanças de Valor/Dia (e categoria/tipo/nome) propagam ao template quando `isRecurring = true`; as projeções de meses futuros recalculam via `observeMonthRows` (Room invalida `recurring_transactions` → `observeActive` re-emite).

---

# 4. LOCALIZED EXCLUSION FOR PROJECTED FUTURE MONTHS

## 4.1 Tabela de exclusões (DB v3)

**Comando 4.1** — crie `data/model/RecurringExclusionEntity.kt`:

```kotlin
package br.com.comercio.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity

@Entity(
    tableName = "recurring_exclusions",
    primaryKeys = ["recurringId", "periodKey"]
)
data class RecurringExclusionEntity(
    @ColumnInfo(name = "recurringId")
    val recurringId: String,
    @ColumnInfo(name = "periodKey")
    val periodKey: String
)
```

**Comando 4.2** — crie `data/local/database/dao/RecurringExclusionDao.kt`:

```kotlin
package br.com.comercio.data.local.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import br.com.comercio.data.model.RecurringExclusionEntity
import kotlinx.coroutines.flow.Flow

@Dao
abstract class RecurringExclusionDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insert(entity: RecurringExclusionEntity)

    @Query("SELECT * FROM recurring_exclusions")
    abstract fun observeAll(): Flow<List<RecurringExclusionEntity>>

    @Query(
        "SELECT COUNT(*) FROM recurring_exclusions " +
        "WHERE recurringId = :id AND periodKey = :periodKey"
    )
    abstract suspend fun exists(id: String, periodKey: String): Int

    @Query(
        "DELETE FROM recurring_exclusions " +
        "WHERE recurringId = :id AND periodKey = :periodKey"
    )
    abstract suspend fun delete(id: String, periodKey: String)

    @Query("DELETE FROM recurring_exclusions WHERE recurringId = :id")
    abstract suspend fun deleteByRecurringId(id: String): Int
}
```

**Comando 4.3** — em `AppDatabase.kt`:
1. Adicione `RecurringExclusionEntity` em `entities` e `version = 3`.
2. Adicione `abstract fun recurringExclusionDao(): RecurringExclusionDao`.
3. Adicione a migration e registre:

```kotlin
private val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `recurring_exclusions` (" +
                "`recurringId` TEXT NOT NULL, " +
                "`periodKey` TEXT NOT NULL, " +
                "PRIMARY KEY(`recurringId`, `periodKey`))"
        )
    }
}

// no builder:
.addMigrations(MIGRATION_1_2, MIGRATION_2_3)
```

## 4.2 Repositório de exclusões

**Comando 4.4** — em `domain/repository/RecurringTransactionRepository.kt`, adicione:

```kotlin
fun observeExclusions(): Flow<Set<String>>
suspend fun excludePeriod(recurringId: String, periodKey: String)
```

**Comando 4.5** — em `RecurringTransactionRepositoryImpl.kt`, adicione o campo `exclusionDao` ao construtor e implemente:

```kotlin
override fun observeExclusions(): Flow<Set<String>> =
    exclusionDao.observeAll().map { list ->
        list.mapTo(mutableSetOf()) { "${it.recurringId}|${it.periodKey}" }
    }

override suspend fun excludePeriod(recurringId: String, periodKey: String) =
    withContext(Dispatchers.IO) {
        exclusionDao.insert(RecurringExclusionEntity(recurringId, periodKey))
    }
```

## 4.3 Projeção respeita exclusões

**Comando 4.6** — em `domain/recurring/RecurringProjection.kt`, adicione o parâmetro e a checagem:

```kotlin
fun project(
    recurring: RecurringTransactionEntity,
    start: Long,
    end: Long,
    today: Calendar,
    excludedPeriodKeys: Set<String> = emptySet()
): List<TransactionEntity> {
    // ... dentro de cada ramo, após calcular periodKey:
    if ("${recurring.id}|$periodKey" in excludedPeriodKeys) return@let / continue
    // (MONTHLY/ANNUAL: retornar lista vazia; WEEKLY: continue do loop)
}
```

Implemente literalmente: no ramo MONTHLY/ANNUAL, troque a checagem de `lastProcessedPeriodKey` por um bloco:

```kotlin
val periodKey = periodKey(recurring.frequency, occurrence)
val exclusionKey = "${recurring.id}|$periodKey"
if (recurring.lastProcessedPeriodKey == periodKey || exclusionKey in excludedPeriodKeys) {
    return emptyList()
}
```

No ramo WEEKLY, adicione ao `continue` existente:

```kotlin
if ("${recurring.id}|${periodKey(recurring.frequency, occurrence)}" in excludedPeriodKeys) continue
```

**Comando 4.7** — em `data/repository/TransactionRepositoryImpl.kt`, adicione `recurringExclusionDao` ao construtor e atualize `observeMonthRows` para combinar 3 fluxos:

```kotlin
override fun observeMonthRows(start: Long, end: Long): Flow<List<TransactionListItem>> =
    combine(
        transactionDao.observeBetween(start, end),
        recurringDao.observeActive(),
        recurringExclusionDao.observeAll()
    ) { realTransactions, recurring, exclusions ->
        val today = Calendar.getInstance()
        val excluded = exclusions.mapTo(mutableSetOf()) {
            "${it.recurringId}|${it.periodKey}"
        }
        val realRows = realTransactions.map { TransactionListItem(it, isProjected = false) }
        val projectedRows = recurring.flatMap { rec ->
            RecurringProjection.project(rec, start, end, today, excluded)
                .map { projected -> TransactionListItem(projected, isProjected = true, rec.id) }
        }
        (realRows + projectedRows).sortedByDescending { it.transaction.timestamp }
    }.flowOn(Dispatchers.Default)
```

**Comando 4.8** — em `RepositoryProvider.kt`, atualize as duas fábricas:

```kotlin
fun provideTransactionRepository(context: Context): TransactionRepository {
    val database = AppDatabase.getInstance(context.applicationContext)
    return TransactionRepositoryImpl(
        transactionDao = database.transactionDao(),
        transactionReportDao = database.transactionReportDao(),
        recurringDao = database.recurringTransactionDao(),
        recurringExclusionDao = database.recurringExclusionDao()
    )
}

fun provideRecurringTransactionRepository(context: Context): RecurringTransactionRepository {
    val database = AppDatabase.getInstance(context.applicationContext)
    return RecurringTransactionRepositoryImpl(
        recurringDao = database.recurringTransactionDao(),
        transactionDao = database.transactionDao(),
        exclusionDao = database.recurringExclusionDao(),
        database = database
    )
}
```

**Comando 4.9** — em `RecurringTransactionRepositoryImpl.processDue` e `materializeProjection`, adicione a checagem de exclusão dentro da transação (o Worker também deve respeitar meses pulados):

```kotlin
// dentro do withTransaction, antes do insert:
if (exclusionDao.exists(entity.id, periodKey) > 0) {
    false
} else {
    // insert + markProcessed (código existente)
}
```

## 4.4 Delete localizado no Histórico

**Comando 4.10** — em `HistoryViewModel.kt`, substitua `deleteById` por:

```kotlin
fun deleteItem(item: TransactionListItem) {
    viewModelScope.launch {
        withContext(Dispatchers.IO) {
            if (item.isProjected) {
                // Exclusão LOCALIZADA: registra o período no mapa de exclusões.
                val recurringId = item.recurringId ?: return@withContext
                val template = recurringRepository.getById(recurringId)
                    ?: return@withContext
                val calendar = java.util.Calendar.getInstance().apply {
                    timeInMillis = item.transaction.timestamp
                }
                val periodKey = RecurringPeriodKey.forTimestamp(
                    template.frequency, calendar
                )
                recurringRepository.excludePeriod(recurringId, periodKey)
            } else {
                // Item real: delete padrão pelo ID.
                repository.deleteById(item.transaction.id)
            }
        }
    }
}
```

Imports: `br.com.comercio.domain.recurring.RecurringPeriodKey`, `kotlinx.coroutines.withContext`, `kotlinx.coroutines.Dispatchers`.

**Comando 4.11** — em `HistoryScreen.kt`, mude o tipo do callback:

```kotlin
onDeleteTransaction: (TransactionListItem) -> Unit
```

**Comando 4.12** — em `HistoryRoute.kt`, adapte:

```kotlin
onDeleteTransaction = { item ->
    scope.launch {
        viewModel.deleteItem(item)
        snackbarHostState.showSnackbar(
            if (item.isProjected) "Previsão removida deste mês"
            else "Lançamento excluído"
        )
    }
}
```

**Comando 4.13** — em `TransactionListUI.kt`, troque `onDelete: (TransactionEntity) -> Unit` por `onDelete: (TransactionListItem) -> Unit` e adicione a lixeira também aos itens previstos (ao lado de "Confirmar"):

```kotlin
if (isProjected) {
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        TextButton(onClick = onConfirmProjection) { /* "Confirmar" existente */ }
        IconButton(onClick = onDelete) {
            Icon(Icons.Filled.Delete, "Excluir previsão deste mês", Modifier.size(16.dp))
        }
    }
} else {
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, "Editar", Modifier.size(16.dp)) }
        IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, "Excluir", Modifier.size(16.dp)) }
    }
}
```

> Semântica: MONTHLY exclui só aquele mês (`periodKey = yyyy-MM`); WEEKLY exclui só aquela semana (`yyyy-Www`); ANNUAL exclui aquele ano (`yyyy`). Meses seguintes permanecem visíveis porque o `periodKey` deles é diferente — o filtro é por chave exata.

---

## Verificação pós-implementação

1. Compilar: `gradlew.bat :app:assembleDebug`; testes: `gradlew.bat :app:testDebugUnitTest`.
2. Migração 2→3: instalar sobre o app atual e confirmar criação de `recurring_exclusions` sem perda de dados.
3. Recorrências: tela sem FAB; tocar na área antiga do FAB não minimiza mais o app.
4. Editar assinatura no Histórico: campos preenchidos + switch ON (verde) com frequência/dia corretos; item avulso abre com switch OFF.
5. Editar valor/dia de assinatura → salvar → conferir que o template mudou (setembro/outubro projetam o novo valor no Dashboard/Histórico).
6. Excluir um item previsto em setembro → some só de setembro; outubro continua mostrando. Excluir item real → delete padrão.
7. Confirmar pagamento + excluir previsto coexistem sem crash; Worker não cria transação em período excluído.


