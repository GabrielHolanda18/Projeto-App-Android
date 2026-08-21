1. Pense antes de programar: Não faça suposições ocultas. Se houver ambiguidade no pedido, pare e peça esclarecimentos.
2. Simplicidade Primeiro: Escreva o menor código possível que resolva o problema. Evite abstrações desnecessárias, códigos especulativos ou engenharia excessiva.
3. Mudanças Cirúrgicas: Altere apenas o arquivo/linhas necessários para a tarefa. Não "melhore" códigos adjacentes, formatações ou comentários ortogonais ao pedido.
4. Execução Orientada a Objetivos: Crie critérios de sucesso claros e loops de verificação/testes antes de entregar o código.


# PLANO DE CORREÇÃO IMEDIATA — Fase 4: Destravar a UI Main Thread no Salvamento

> Sintoma: banco salva rápido (10–50ms), mas o formulário demora ~8s para limpar os campos ou fechar. Estado de limpeza "preso" na fila.
> Stack: Jetpack Compose + Coroutines/Flow + Room/SQLCipher.

## Índice de arquivos-alvo

| Seção | Arquivo | Ação |
|---|---|---|
| 1 | `data/repository/TransactionRepositoryImpl.kt` | Substituir `emit` por `tryEmit` no sinal de invalidação |
| 1 | `presentation/ui/features/add/AddTransactionRoute.kt` | Navegar/resetar ANTES do snackbar |
| 2 | `presentation/ui/features/add/AddTransactionViewModel.kt` | Garantir `Saved` em `Main.immediate` isolado do refresh |
| 2/3 | `data/repository/TransactionRepositoryImpl.kt` | `flowOn(Dispatchers.Default)` nas cadeias de relatório |
| 3 | `presentation/ui/features/dashboard/DashboardViewModel.kt` | `flowOn(Default)` + `distinctUntilChanged` |
| 3 | Auditoria | Procurar `.collect{}`/`.first()` bloqueantes no fluxo de save |

---

## DIAGNÓSTICO CONFIRMADO (cadeia causal do congelamento)

1. `TransactionRepositoryImpl.kt:71-72` — `insert` termina com `invalidation.emit(Unit)`. Em `MutableSharedFlow(replay = 1)`, **`emit` suspende** quando há assinantes lentos que ainda não consumiram o valor anterior. O `DashboardViewModel` (vivo no back stack via `stateIn(WhileSubscribed(5_000))`) é um assinante cuja cadeia roda no contexto `Main.immediate` — o `emit` do repositório aguarda esse coletor, **bloqueando a corrotina de escrita** antes de `_uiState.value = Saved`.
2. `AddTransactionRoute.kt:30-37` — quando `Saved` finalmente chega, `snackbarHostState.showSnackbar(...)` **suspende ~4s** (duração do snackbar) ANTES de `onNavigateBack()`/`viewModel.reset()`. Ou seja: limpeza/navegação só acontecem depois do snackbar terminar.
3. Soma: atraso do `emit` (aguardando coletor lento na Main) + ~4s de snackbar + recomposição/re-query do Dashboard ao voltar ≈ **8s percebidos**.

---

# 1. DESACOPLAMENTO DO REFRESH DA TELA

**Regra:** o `repository.insert()` deve retornar assim que a DAO terminar. O sinal de atualização das telas de leitura (Home/Histórico) NUNCA pode bloquear o fluxo de escrita.

**Comando 1.1 — `TransactionRepositoryImpl.kt`:** troque `invalidation.emit(Unit)` por `invalidation.tryEmit(Unit)` em TODOS os métodos de escrita (`insert`, `insertAll`, `update`, `delete`, `deleteById`). `tryEmit` é não-suspensivo; como o `SharedFlow` tem `replay = 1`, o último sinal é sempre preservado para o próximo coletor — nenhuma atualização é perdida:

```kotlin
override suspend fun insert(transaction: TransactionEntity): Long =
    transactionDao.insert(transaction).also { invalidation.tryEmit(Unit) }

override suspend fun update(transaction: TransactionEntity) =
    transactionDao.update(transaction).also { invalidation.tryEmit(Unit) }

override suspend fun delete(transaction: TransactionEntity) =
    transactionDao.delete(transaction).also { invalidation.tryEmit(Unit) }

override suspend fun insertAll(transactions: List<TransactionEntity>) =
    transactionDao.applyBatch(transactions).also { invalidation.tryEmit(Unit) }

override suspend fun deleteById(id: String): Int =
    transactionDao.deleteById(id).also { invalidation.tryEmit(Unit) }
```

**Comando 1.2 — `AddTransactionRoute.kt`:** no bloco `Saved`, execute a navegação/reset PRIMEIRO e dispare o snackbar em corrotina filha. O `SnackbarHost` vive no `Scaffold` raiz de `ComercioApp.kt` e sobrevive à navegação:

```kotlin
AddTransactionUiState.Saved -> {
    // 1) Destrava a UI imediatamente
    if (editing) onNavigateBack() else viewModel.reset()
    // 2) Snackbar não-bloqueante (corrotina filha)
    launch { snackbarHostState.showSnackbar(if (editing) "Transação atualizada" else "Transação salva") }
}
```

---

# 2. USO DE COROUTINE SCOPES CORRETOS

**Regra:** `viewModelScope` usa `Dispatchers.Main.immediate` por padrão — atualizações de `StateFlow` são aplicadas de forma síncrona e imediata quando chamadas nesse contexto. O problema nunca foi o `StateFlow`, e sim a ordem/suspensão ao redor dele.

**Comando 2.1 — `AddTransactionViewModel.submit()`:** confirme a estrutura abaixo. `_uiState.value = Saved` deve ser uma linha isolada, executada imediatamente após o bloco de escrita, sem nenhuma operação suspensiva entre os dois:

```kotlin
fun submit() {
    if (_uiState.value is AddTransactionUiState.Saving) return
    val validation = TransactionValidator.validate(_formState.value)
    if (validation is TransactionValidationResult.Invalid) {
        _uiState.value = AddTransactionUiState.ValidationError(validation.errors)
        return
    }

    val validated = (validation as TransactionValidationResult.Valid).transaction
    val editingId = _formState.value.editingId

    _uiState.value = AddTransactionUiState.Saving
    viewModelScope.launch { // Dispatchers.Main.immediate
        try {
            writeMutex.withLock {
                if (editingId != null) {
                    val existing = repository.getById(editingId)
                        ?: error("Lançamento não encontrado.")
                    repository.update(existing.copy(
                        type = validated.type,
                        amount = validated.amount,
                        category = validated.category,
                        description = validated.description
                    ))
                } else {
                    repository.insert(
                        TransactionEntity.create(
                            type = validated.type,
                            amount = validated.amount,
                            category = validated.category,
                            description = validated.description
                        )
                    )
                }
            }
            // Linha isolada, imediata — nada deve rodar entre o insert e esta linha
            _uiState.value = AddTransactionUiState.Saved
        } catch (e: CancellationException) {
            throw e
        } catch (cause: Exception) {
            _uiState.value = AddTransactionUiState.SaveError(
                message = cause.message ?: "Falha ao salvar a transação.",
                cause = cause
            )
        }
    }
}
```

**Comando 2.2 — `reset()`:** mantenha como está (já é síncrono em Main); NÃO envolva `reset()` em coroutine de IO e não o chame dentro de `submit()` — o reset deve ser acionado pela Route (Comando 1.2) para preservar a ordem `Saved → limpeza → snackbar`.

**Comando 2.3 — Refresh em background (`TransactionRepositoryImpl.kt`):** aplique `.flowOn(Dispatchers.Default)` nas cadeias de relatório para que o recálculo engatilhado pela invalidação NÃO seja orquestrado na Main:

```kotlin
override fun observeSummaryDay(start: Long, end: Long): Flow<List<PeriodSummary>> =
    invalidation.flatMapLatest {
        flow { emit(transactionReportDao.sumByDay(start, end)) }
    }.flowOn(Dispatchers.Default)
```

Aplique o mesmo padrão a `observeSummaryWeek`, `observeSummaryMonth`, `observeSummaryYear`, `observeTotals`, `observeNetBalance`, `observeExpensesByCategory`.

---

# 3. EVITAR OPERAÇÕES BLOQUEANTES NA VIEWMODEL

**Comando 3.1 — Auditoria de bloqueios no fluxo de save:** procure (via `grep`) e elimine qualquer ocorrência de `.collect { }`, `.first()`, `.single()`, `runBlocking`, `Thread.sleep` dentro de `submit()`, `loadForEdit()` e no caminho `insert → Saved`:
- Resultado atual: **nenhuma** ocorrência em `AddTransactionViewModel` — o único ponto suspensivo oculto era o `invalidation.emit(Unit)` do repositório (corrigido no Comando 1.1).

**Comando 3.2 — `CategorySuggestions.kt`:** o `collect` da linha 24 roda em `viewModelScope` (Main), mas é assíncrono e independente do save — NÃO alterar. Confirmar apenas que `observe(scope)` é chamado UMA vez (`init` do ViewModel, linha 34-36) para não duplicar coletores.

**Comando 3.3 — `DashboardViewModel.kt`:** mova o processamento agregado para `Dispatchers.Default` e evite recomposições redundantes:

```kotlin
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
```

---

# EXEMPLO COMPARATIVO — ERRADO (BLOQUEADO) vs CERTO (ASSÍNCRONO IMEDIATO)

## ViewModel

### ❌ Errado (atual) — refresh acoplado à escrita

```kotlin
// Repository: emit PODE suspender esperando coletor lento
override suspend fun insert(transaction: TransactionEntity): Long =
    transactionDao.insert(transaction).also { invalidation.emit(Unit) }

// Route: snackbar bloqueia a navegação/limpeza
AddTransactionUiState.Saved -> {
    snackbarHostState.showSnackbar("Transação salva")  // suspende ~4s
    if (editing) onNavigateBack() else viewModel.reset()
}
```

### ✅ Certo — escrita termina, UI destrava, refresh segue em background

```kotlin
// Repository: tryEmit nunca suspende; replay=1 preserva o sinal
override suspend fun insert(transaction: TransactionEntity): Long =
    transactionDao.insert(transaction).also { invalidation.tryEmit(Unit) }
```

```kotlin
// ViewModel: Saved imediato na linha seguinte ao insert
_uiState.value = AddTransactionUiState.Saving
viewModelScope.launch {
    try {
        writeMutex.withLock { repository.insert(transaction) }
        _uiState.value = AddTransactionUiState.Saved   // <-- imediato, nada antes
    } catch (e: CancellationException) {
        throw e
    } catch (cause: Exception) {
        _uiState.value = AddTransactionUiState.SaveError(cause.message ?: "Falha ao salvar.")
    }
}
```

```kotlin
// Route: destrava primeiro, snackbar depois (não-bloqueante)
AddTransactionUiState.Saved -> {
    if (editing) onNavigateBack() else viewModel.reset()   // limpa/fecha AGORA
    launch { snackbarHostState.showSnackbar("Transação salva") } // aviso em paralelo
}
```

---

## Verificação pós-implementação

1. Compilar: `gradlew.bat :app:assembleDebug`.
2. Testes: `gradlew.bat :app:testDebugUnitTest`.
3. Teste manual: salvar nova transação → campos limpam **imediatamente** (<100ms) e snackbar aparece em paralelo; editar → volta ao Dashboard na hora.
4. Instrumente `SystemClock.elapsedRealtime()` entre o retorno de `repository.insert` e `_uiState.value = Saved` — alvo < 10ms.
