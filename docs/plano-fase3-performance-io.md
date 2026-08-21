1. Pense antes de programar: Não faça suposições ocultas. Se houver ambiguidade no pedido, pare e peça esclarecimentos.
2. Simplicidade Primeiro: Escreva o menor código possível que resolva o problema. Evite abstrações desnecessárias, códigos especulativos ou engenharia excessiva.
3. Mudanças Cirúrgicas: Altere apenas o arquivo/linhas necessários para a tarefa. Não "melhore" códigos adjacentes, formatações ou comentários ortogonais ao pedido.
4. Execução Orientada a Objetivos: Crie critérios de sucesso claros e loops de verificação/testes antes de entregar o código.

# PLANO DE EXECUÇÃO — Fase 3: Otimização de Performance (IO/Thread) no Salvamento de Transação

> Stack confirmado: **Jetpack Compose + Material 3**, **Kotlin Coroutines/Flow**, **Room + SQLCipher** (`net.zetetic:sqlcipher-android:4.18.0`). Diagnóstico de referência: INSERT bruto leva 10–50ms; o gargalo ocorre no fluxo imediatamente após `repository.insert()` até `_uiState.value = Saved` surtir efeito visual.

## Índice de arquivos-alvo

| Seção | Arquivo | Ação |
|---|---|---|
| 1 | `presentation/ui/features/add/AddTransactionRoute.kt` | Reordenar navegação/snackbar (UX assíncrona) |
| 2 | `presentation/ui/features/add/AddTransactionViewModel.kt` | Ajustes de dispatcher no submit |
| 2 | `data/local/database/dao/TransactionReportDao.kt` | Converter relatórios `suspend` → `Flow` |
| 2 | `data/repository/TransactionRepositoryImpl.kt` | Eliminar `observeAll().flatMapLatest`; `flowOn(Default)`; `withContext(IO)` |
| 2 | `domain/repository/TransactionRepository.kt` | Atualizar assinaturas para `Flow` |
| 2 | `data/local/database/AppDatabase.kt` | Habilitar WAL (SQLCipher) |
| 2 | `ComercioApplication.kt` | Warm-up do banco em background |
| 2 | `presentation/ComercioApp.kt` | Leitura de prefs fora da Main (`produceState`) |
| 3 | `presentation/ui/features/dashboard/DashboardViewModel.kt` | `flowOn(Default)` + `distinctUntilChanged` |
| 3 | `presentation/ui/features/dashboard/DashboardScreen.kt` | `remember(data)` para derivados |
| 3 | `presentation/ui/features/dashboard/*.kt` | Revisão de recomposição (Donut, Summary, TopExpenses) |

---

# 1. ETAPA DE PROVÁVEIS CAUSAS (o que verificar antes de aplicar as ações)

1. **Verifique `AddTransactionRoute.kt:25-37`** — confirme que `onNavigateBack()` e `viewModel.reset()` estão DENTRO do `LaunchedEffect` APÓS `showSnackbar(...)`. `showSnackbar` é corrotina suspensiva com duração ~4s (duração do snackbar); tudo que vem depois dela fica bloqueado por esse período. Este é o sintoma exato relatado ("trava por segundos antes do sucesso").
2. **Verifique `TransactionRepositoryImpl.kt`** — procure o padrão `observeAll().flatMapLatest { flow { emit(...) } }` em TODOS os métodos de relatório (`observeSummaryDay/Week/Month/Year`, `observeTotals`, `observeNetBalance`, `observeExpensesByCategory`). Cada ocorrência é uma cadeia de re-query independente que re-executa `SELECT *` (tabela inteira) a cada invalidação (INSERT/DELETE/UPDATE).
3. **Verifique `DashboardViewModel.kt:38-56` e `HistoryViewModel.kt:22-26`** — ambos usam `stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ...)`. Os ViewModels são escopados ao back stack e permanecem VIVOS por até 5s após a tela sair de composição. Salvar uma transação logo após sair do Dashboard/Histórico dispara a cascata de re-queries descrita no item 2.
4. **Verifique se `map`/`combine`/`buildSlices` rodam sem `.flowOn(Dispatchers.Default)`** — no contexto atual, rodam no coletor (`viewModelScope` = `Dispatchers.Main.immediate`).
5. **Verifique `AppDatabase.kt:37-48`** — confirme que NÃO há `.setJournalMode(...)`. SQLCipher sem WAL usa journal mode que serializa leituras atrás do lock exclusivo de escrita.
6. **Verifique `ComercioApp.kt:53-55`** — leitura de `SharedPreferences` (`establishmentRepository.read()`) em `remember {}` durante a composição (Main).
7. **Instrumente (opcional, para prova definitiva):** adicione `SystemClock.elapsedRealtime()` entre `repository.insert(...)`, o retorno da DAO, o `_uiState.value = Saved` e o `onNavigateBack()`, e logue os deltas. Alvo pós-otimização: < 100ms entre insert e `Saved`.

---

# 2. PLANO DE AÇÃO 1 — UX ASSÍNCRONA (Instant Feedback)

**Comando:** Reordene o tratamento de `Saved` em `AddTransactionRoute.kt` — navegue/resete IMEDIATAMENTE e dispare o snackbar em corrotina separada. O `SnackbarHost` vive no `Scaffold` raiz de `ComercioApp.kt`, então sobrevive à navegação.

Corrija `AddTransactionRoute.kt`:

```kotlin
LaunchedEffect(uiState) {
    when (val state = uiState) {
        is AddTransactionUiState.SaveError -> snackbarHostState.showSnackbar(state.message)
        AddTransactionUiState.Saved -> {
            // 1) Navegue/resete imediatamente — nunca espere o snackbar
            if (editing) onNavigateBack() else viewModel.reset()
            // 2) Snackbar em corrotina filha (não bloqueia a navegação)
            launch { snackbarHostState.showSnackbar(if (editing) "Transação atualizada" else "Transação salva") }
        }
        else -> Unit
    }
}
```

**Comando:** Em `AddTransactionViewModel.submit()`, mantenha `_uiState.value = Saving` no início e `_uiState.value = Saved` imediatamente após o retorno do `repository.insert` (já é o caso — não adicione nenhum trabalho extra entre os dois).

**Comando:** Verifique que `AddTransactionScreen` deriva o spinner de `uiState is Saving` — com o reorder acima, o spinner some imediatamente e a navegação ocorre sem espera.

---

# 3. PLANO DE AÇÃO 2 — OTIMIZAÇÃO DE COROUTINES E DISPATCHERS

## 3.1 Estrutura ideal ViewModel → Repository (padrão a adotar)

```kotlin
// ViewModel — apenas orquestração e estado
class DashboardViewModel(private val repository: TransactionRepository) : ViewModel() {

    val uiState: StateFlow<UiState<DashboardData>> =
        _selectedPeriod.flatMapLatest { period ->
            val (start, end) = periodBounds(period)
            combine(
                repository.observeTotals(start, end),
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
        .flowOn(Dispatchers.Default)   // map/combine/buildSlices fora da Main
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState.Loading)
}
```

```kotlin
// Repository — consultas reativas DIRETAS no DAO (sem observeAll + flatMapLatest)
override fun observeTotals(start: Long, end: Long): Flow<PeriodTotals> =
    transactionReportDao.observeTotalsBetween(start, end)
        .flowOn(Dispatchers.Default)

override suspend fun insert(transaction: TransactionEntity): Long =
    withContext(Dispatchers.IO) { transactionDao.insert(transaction) }
```

## 3.2 Converta os relatórios de `suspend` para `Flow`

**Comando:** Em `TransactionReportDao.kt`, troque `suspend fun` por `fun ... : Flow<...>` nos métodos `sumByDay`, `sumByWeek`, `sumByMonth`, `sumByYear`, `totalsBetween`, `netBalance`, `expensesByCategory` (mantenha as mesmas SQLs). Exemplo:

```kotlin
@Query("...mesma SQL...")
fun observeTotalsBetween(startInclusive: Long, endExclusive: Long): Flow<PeriodTotals>
```

Com isso o Room re-executa **apenas o relatório** na invalidação da tabela, eliminando o `SELECT *` completo duplicado por cadeia.

**Comando:** Em `TransactionRepositoryImpl.kt`, substitua TODOS os padrões:

```kotlin
// ANTES (padrão problemático — remover)
transactionDao.observeAll().flatMapLatest {
    flow { emit(transactionReportDao.sumByMonth(start, end)) }
}

// DEPOIS (chamada direta ao novo Flow do DAO)
transactionReportDao.observeSumByMonth(start, end)
    .flowOn(Dispatchers.Default)
```

Aplique o mesmo a `observeSummaryDay/Week/Month/Year`, `observeTotals`, `observeNetBalance`, `observeExpensesByCategory`. Mantenha `observeAll()`/`observeByType()`/`observeBetween()` apenas onde o histórico os consome.

**Comando:** Em `TransactionRepository.kt` (domínio), atualize as assinaturas dos relatórios para retornar `Flow<...>` (sem mudança de nomes), importando os tipos dos DAOs.

## 3.3 Inserts/updates com `Dispatchers.IO`

**Comando:** Em `TransactionRepositoryImpl.kt`, envolva `insert`, `insertAll`, `update`, `delete`, `deleteById` e `getById` com `withContext(Dispatchers.IO)`. Exemplo:

```kotlin
override suspend fun insert(transaction: TransactionEntity): Long =
    withContext(Dispatchers.IO) { transactionDao.insert(transaction) }
```

**Comando:** Em `AddTransactionViewModel.submit()`, mantenha a escrita no `viewModelScope`; o `withContext(IO)` do repositório (somado ao executor interno do Room) garante que nada pesado toque a Main entre o insert e o `Saved`.

## 3.4 SQLCipher — WAL e warm-up

**Comando:** Em `AppDatabase.kt`, adicione o journal mode WAL no builder:

```kotlin
Room.databaseBuilder(
    context.applicationContext,
    AppDatabase::class.java,
    DB_NAME
)
    .openHelperFactory(cipherFactory)
    .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
    .build()
```

WAL elimina a serialização leitura/escrita: as re-queries de relatório não bloqueiam mais atrás do lock exclusivo da escrita.

**Comando:** Em `ComercioApplication.kt`, crie um `CoroutineScope` de aplicação e faça o warm-up do banco em background (primeira inicialização do SQLCipher envolve derivação de chave/`System.loadLibrary`, que pode custar segundos se executada na Main durante a primeira composição):

```kotlin
class ComercioApplication : Application() {
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        applicationScope.launch {
            RepositoryProvider.provideTransactionRepository(this@ComercioApplication)
        }
    }
}
```

**Comando:** Em `ComercioApp.kt:53-55`, substitua a leitura de `SharedPreferences` durante a composição por `produceState`:

```kotlin
val establishmentName by produceState<String?>(initialValue = null, currentDestination) {
    value = withContext(Dispatchers.IO) {
        RepositoryProvider.provideEstablishmentRepository(context).read()
    }
}
```

Adicione os imports: `androidx.compose.runtime.produceState`, `kotlinx.coroutines.Dispatchers`, `kotlinx.coroutines.withContext`.

---

# 4. PLANO DE AÇÃO 3 — ANÁLISE DE RECOMPOSIÇÃO (Jetpack Compose)

**Comando:** Em `DashboardViewModel.kt`, aplique `.distinctUntilChanged()` antes de `.stateIn(...)` (evita recomposição quando o resultado agregado não mudou).

**Comando:** Em `DashboardScreen.kt`, remova cálculos derivados inline do corpo composable e use `remember(data)`:

```kotlin
val slices = remember(data) { data.slices }
val reach = remember(data.income, data.expense) { reachSlices(data.income, data.expense) }
```

**Comando:** Em `DashboardScreen.kt`, mova a transformação `data.slices.mapIndexed { ... CategoryTotal(...) to DonutColors[...] }` para um `remember(data.slices) { ... }` antes de passar a `TopExpensesList`.

**Comando:** Em `TopExpensesList.kt` e `DonutChart.kt`, declare as listas de cores como `private val` de topo (imutáveis, fora da composição) e nunca crie listas novas dentro do corpo do composable sem `remember`.

**Comando:** Em `SummaryCards.kt`, se houver animações de valor, use `animateFloatAsState(targetValue, ...)` com `remember` no alvo; evite `key(...)` desnecessário.

**Comando:** Mantenha `collectAsStateWithLifecycle()` (já usado em todas as rotas) — garante que as coleções parem quando a tela sai do primeiro plano/back stack, reduzindo trabalho de invalidação em telas invisíveis.

**Comando (opcional):** Se o Dashboard continuar pesado ao voltar do formulário, troque `SharingStarted.WhileSubscribed(5_000)` por `SharingStarted.WhileSubscribed(0)` nas VMs de dashboard/histórico para cortar imediatamente o trabalho em background (avalie perda de cache de estado em rotação).

---

## Verificação pós-implementação

1. Compilar: `gradlew.bat :app:assembleDebug`.
2. Rodar os testes existentes: `gradlew.bat :app:testDebugUnitTest` (não devem quebrar — as mudanças preservam as interfaces públicas de domínio).
3. Teste manual: salvar nova transação → spinner some e formulário reseta imediatamente (snackbar aparece sem travar a tela); editar → volta ao Dashboard imediatamente.
4. Instrumente `SystemClock.elapsedRealtime()` entre `insert` e `Saved` — alvo < 100ms.
