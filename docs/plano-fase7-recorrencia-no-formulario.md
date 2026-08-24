# PLANO DE IMPLEMENTAÇÃO — Fase 7: Integrar Recorrência ao Formulário de Transação (UI)

> Contexto verificado: o engine de background (Worker/WorkManager/Room) está completo. Já existem componentes reutilizáveis em `presentation/ui/features/recurring/components/` (`ServicePresets`, `RecurringFrequencySelector`, `DueDaySelector`) e o `RecurringTransactionRepository` exposto em `RepositoryProvider.provideRecurringTransactionRepository(context)`.
> Objetivo: adicionar ao `AddTransactionScreen` o toggle "Repetir esta transação", as opções de frequência/dia, os chips de serviços populares, e mapear esses estados para o salvamento (transação + recorrência).

## Arquivos-alvo

| Arquivo | Ação |
|---|---|
| `features/add/AddTransactionFormState.kt` | Adicionar estados de recorrência |
| `features/add/TransactionValidator.kt` | Validar dueDay/dueMonth |
| `features/add/AddTransactionViewModel.kt` | Callbacks + mapper no submit + Factory |
| `features/add/components/FrequencyDropdown.kt` | **Novo** — ExposedDropdownMenuBox |
| `features/add/components/ServicePresetChips.kt` | **Novo** — LazyRow de AssistChips |
| `features/add/AddTransactionScreen.kt` | Toggle + AnimatedVisibility + integração |
| `features/add/AddTransactionRoute.kt` | Repassar novos callbacks |
| `features/recurring/components/DueDaySelector.kt` | Param `errorMessage` opcional |

---

# 1. RECURRING TOGGLE SWITCH

## 1.1 Estado do formulário

**Comando:** substitua `AddTransactionFormState.kt`:

```kotlin
package br.com.comercio.presentation.ui.features.add

import br.com.comercio.data.model.RecurringFrequency
import br.com.comercio.data.model.TransactionType

data class AddTransactionFormState(
    val type: TransactionType = TransactionType.EXPENSE,
    val amountText: String = "",
    val categoryText: String = "",
    val descriptionText: String = "",
    val editingId: String? = null,
    // --- Novos estados de recorrência ---
    val isRecurring: Boolean = false,
    val frequency: RecurringFrequency = RecurringFrequency.MONTHLY,
    val dueDay: Int = 1,        // 1..31 (MONTHLY/ANNUAL) ou Calendar.DAY_OF_WEEK 1..7 (WEEKLY)
    val dueMonth: Int? = null   // 1..12 — usado apenas em ANNUAL
)
```

## 1.2 Linha do Switch no formulário

**Comando:** em `AddTransactionScreen.kt`, adicione logo APÓS o `FormTextField` de descrição (dentro do `Column` rolável, antes do fechamento), o bloco:

```kotlin
if (!isEditing) {
    RecurringToggle(
        checked = formState.isRecurring,
        onCheckedChange = onRecurringChanged,
        enabled = !saving
    )
}
```

**Comando:** crie o composable `RecurringToggle` no mesmo arquivo (ou em `components/`):

```kotlin
@Composable
private fun RecurringToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(NeutralSurfaceVariant)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Repetir esta transação",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "É uma assinatura? Gera automaticamente todo mês",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = OnPrimary,
                checkedTrackColor = Primary
            )
        )
    }
}
```

**Imports necessários** em `AddTransactionScreen.kt`:
```kotlin
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.*
import br.com.comercio.presentation.theme.NeutralSurfaceVariant
import br.com.comercio.presentation.theme.Primary
import br.com.comercio.presentation.theme.OnPrimary
```

---

# 2. FREQUENCY AND DUE DAY SELECTORS (AnimatedVisibility)

**Comando:** em `AddTransactionScreen.kt`, logo após o `RecurringToggle`:

```kotlin
AnimatedVisibility(
    visible = formState.isRecurring && !isEditing,
    enter = expandVertically() + fadeIn(),
    exit = shrinkVertically() + fadeOut()
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1) Chips de serviços populares (Premium UX)
        ServicePresetChips(
            onPresetSelected = onPresetSelected,
            enabled = !saving
        )

        // 2) Frequência (ExposedDropdownMenuBox)
        FrequencyDropdown(
            selected = formState.frequency,
            onSelect = onFrequencyChanged,
            errorMessage = dueMonthError
        )

        // 3) Dia do vencimento (reusa DueDaySelector existente)
        DueDaySelector(
            frequency = formState.frequency,
            dueDay = formState.dueDay,
            dueMonth = formState.dueMonth,
            onDueDayChanged = onDueDayChanged,
            onDueMonthChanged = onDueMonthChanged,
            errorMessage = dueDayError
        )
    }
}
```

## 2.1 Novo componente `components/FrequencyDropdown.kt`

```kotlin
package br.com.comercio.presentation.ui.features.add.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import br.com.comercio.data.model.RecurringFrequency

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FrequencyDropdown(
    selected: RecurringFrequency,
    onSelect: (RecurringFrequency) -> Unit,
    modifier: Modifier = Modifier,
    errorMessage: String? = null
) {
    var expanded by remember { mutableStateOf(false) }
    val labels = mapOf(
        RecurringFrequency.MONTHLY to "Mensal",
        RecurringFrequency.WEEKLY to "Semanal",
        RecurringFrequency.ANNUAL to "Anual"
    )

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = modifier
    ) {
        OutlinedTextField(
            value = labels[selected].orEmpty(),
            onValueChange = {},
            readOnly = true,
            label = { Text("Frequência") },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
            shape = RoundedCornerShape(12.dp),
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            isError = errorMessage != null,
            supportingText = { if (errorMessage != null) Text(errorMessage) },
            singleLine = true
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            RecurringFrequency.entries.forEach { frequency ->
                DropdownMenuItem(
                    text = { Text(labels[frequency].orEmpty()) },
                    onClick = {
                        onSelect(frequency)
                        expanded = false
                    }
                )
            }
        }
    }
}
```

## 2.2 Due Day Selector (reuso)

**Comando:** o `DueDaySelector` existente (`features/recurring/components/DueDaySelector.kt`) já cobre os 3 casos: MONTHLY = chips 1..31 ("Dias 29–31 caem no último dia do mês"), ANNUAL = dropdown de mês + chips 1..31, WEEKLY = SegmentedButtons Dom..Sáb. Adicione apenas o parâmetro opcional `errorMessage` e exiba-o no final do `Column`:

```kotlin
@Composable
fun DueDaySelector(
    frequency: RecurringFrequency,
    dueDay: Int,
    dueMonth: Int?,
    onDueDayChanged: (Int) -> Unit,
    onDueMonthChanged: (Int) -> Unit,
    modifier: Modifier = Modifier,
    errorMessage: String? = null
)
```
E, no início do corpo de cada branch, propague `modifier`; ao final, adicione:
```kotlin
if (errorMessage != null) {
    Text(
        text = errorMessage,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error
    )
}
```

---

# 3. POPULAR SERVICES QUICK-SELECTION CHIPS (Premium UX)

**Comando:** crie `components/ServicePresetChips.kt` (reusa `ServicePresets` de `recurring.components`):

```kotlin
package br.com.comercio.presentation.ui.features.add.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import br.com.comercio.presentation.ui.features.recurring.components.ServicePreset
import br.com.comercio.presentation.ui.features.recurring.components.ServicePresets

@Composable
fun ServicePresetChips(
    onPresetSelected: (ServicePreset) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Column(modifier = modifier) {
        Text(
            text = "Serviços populares",
            style = MaterialTheme.typography.labelLarge
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 4.dp)
        ) {
            items(ServicePresets.list, key = { it.name }) { preset ->
                AssistChip(
                    onClick = { onPresetSelected(preset) },
                    enabled = enabled,
                    label = { Text(preset.name) },
                    leadingIcon = {
                        Icon(
                            imageVector = preset.icon,
                            contentDescription = null,
                            tint = preset.brandColor
                        )
                    },
                    colors = AssistChipDefaults.assistChipColors(
                        leadingIconContentColor = preset.brandColor
                    )
                )
            }
        }
    }
}
```

**Comportamento do clique (no ViewModel — Seção 4):** preenche `descriptionText` = nome do serviço (o "Título" da transação), `categoryText` = categoria padrão, liga `isRecurring = true` e fixa `frequency = MONTHLY`. O valor monetário NÃO é preenchido (planos variam).

---

# 4. UI STATE MAPPER (estado → salvamento)

## 4.1 ViewModel — callbacks e mapper

**Comando:** em `AddTransactionViewModel.kt`:

1. Adicione a dependência do repositório de recorrência no construtor:
```kotlin
class AddTransactionViewModel(
    private val repository: TransactionRepository,
    private val recurringRepository: RecurringTransactionRepository
) : ViewModel()
```

2. Adicione os novos callbacks:
```kotlin
fun onRecurringChanged(checked: Boolean) {
    _formState.update { it.copy(isRecurring = checked) }
}

fun onFrequencyChanged(frequency: RecurringFrequency) {
    _formState.update { it.copy(frequency = frequency) }
}

fun onDueDayChanged(day: Int) {
    _formState.update { it.copy(dueDay = day) }
}

fun onDueMonthChanged(month: Int) {
    _formState.update { it.copy(dueMonth = month) }
}

fun onPresetSelected(preset: ServicePreset) {
    _formState.update {
        it.copy(
            type = TransactionType.EXPENSE,
            categoryText = preset.category,
            descriptionText = preset.name,
            isRecurring = true,
            frequency = RecurringFrequency.MONTHLY
        )
    }
}
```

3. Atualize o `submit()` — após inserir/atualizar a transação normal, insira a recorrência **no mesmo lock** (mapeamento `isRecurring/frequency/dueDay` → `RecurringTransactionEntity`):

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
    val form = _formState.value

    _uiState.value = AddTransactionUiState.Saving
    viewModelScope.launch {
        writeMutex.withLock {
            try {
                if (editingId != null) {
                    val existing = repository.getById(editingId)
                        ?: error("Lançamento não encontrado.")
                    repository.update(
                        existing.copy(
                            type = validated.type,
                            amount = validated.amount,
                            category = validated.category,
                            description = validated.description
                        )
                    )
                } else {
                    repository.insert(
                        TransactionEntity.create(
                            type = validated.type,
                            amount = validated.amount,
                            category = validated.category,
                            description = validated.description
                        )
                    )

                    // MAPPER: se for recorrência, cria a assinatura p/ o Worker
                    if (form.isRecurring) {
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
                    }
                }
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
}
```

4. Atualize a Factory:
```kotlin
AddTransactionViewModel(
    repository = RepositoryProvider.provideTransactionRepository(context),
    recurringRepository = RepositoryProvider.provideRecurringTransactionRepository(context)
)
```

5. **Regra:** em modo edição (`editingId != null`), o toggle fica oculto (`!isEditing` na UI) e o mapper não insere recorrência (edições de assinatura são feitas na tela de Recorrências).

## 4.2 Validator

**Comando:** em `TransactionValidator.kt`, adicione os erros e a validação:

```kotlin
sealed interface TransactionValidationError {
    data object InvalidAmount : TransactionValidationError
    data object AmountMustBePositive : TransactionValidationError
    data object EmptyCategory : TransactionValidationError
    data object InvalidDueDay : TransactionValidationError
    data object InvalidDueMonth : TransactionValidationError
}
```

Em `validate(...)`, após a checagem de categoria:
```kotlin
if (form.isRecurring) {
    if (form.dueDay !in 1..31) {
        errors += TransactionValidationError.InvalidDueDay
    }
    if (form.frequency == RecurringFrequency.ANNUAL && form.dueMonth == null) {
        errors += TransactionValidationError.InvalidDueMonth
    }
}
```

## 4.3 Erros na tela

**Comando:** em `AddTransactionScreen.kt`, derive os novos erros junto aos existentes:

```kotlin
val dueDayError = if (errors.any { it == TransactionValidationError.InvalidDueDay }) {
    "Dia de vencimento inválido"
} else {
    null
}
val dueMonthError = if (errors.any { it == TransactionValidationError.InvalidDueMonth }) {
    "Selecione o mês de vencimento"
} else {
    null
}
```

E atualize a assinatura do composable:
```kotlin
fun AddTransactionScreen(
    formState: AddTransactionFormState,
    uiState: AddTransactionUiState,
    categories: List<String>,
    onAddCategory: (String) -> Unit,
    onTypeSelected: (TransactionType) -> Unit,
    onAmountChanged: (String) -> Unit,
    onCategoryChanged: (String) -> Unit,
    onDescriptionChanged: (String) -> Unit,
    onRecurringChanged: (Boolean) -> Unit,
    onFrequencyChanged: (RecurringFrequency) -> Unit,
    onDueDayChanged: (Int) -> Unit,
    onDueMonthChanged: (Int) -> Unit,
    onPresetSelected: (ServicePreset) -> Unit,
    onSubmit: () -> Unit,
    isEditing: Boolean = false
)
```

## 4.4 Route

**Comando:** em `AddTransactionRoute.kt`, repasse os novos callbacks:

```kotlin
AddTransactionScreen(
    formState = formState,
    uiState = uiState,
    categories = categories,
    onAddCategory = viewModel::addCategory,
    onTypeSelected = viewModel::onTypeSelected,
    onAmountChanged = viewModel::onAmountChanged,
    onCategoryChanged = viewModel::onCategoryChanged,
    onDescriptionChanged = viewModel::onDescriptionChanged,
    onRecurringChanged = viewModel::onRecurringChanged,
    onFrequencyChanged = viewModel::onFrequencyChanged,
    onDueDayChanged = viewModel::onDueDayChanged,
    onDueMonthChanged = viewModel::onDueMonthChanged,
    onPresetSelected = viewModel::onPresetSelected,
    onSubmit = viewModel::submit,
    isEditing = editing
)
```

---

# REGRAS DE ESTILO (Material 3 — premium finance)

1. Espaçamento: `Arrangement.spacedBy(16.dp)` no `Column` principal; 8.dp entre chips; 4.dp nos seletores de dia.
2. Cantos: inputs `RoundedCornerShape(12.dp)`, card do toggle `RoundedCornerShape(16.dp)`, botão salvar `56.dp`/`16.dp` (inalterados).
3. Cores: sempre de `Color.kt`/`MaterialTheme` (exceção: `brandColor` dos presets, que é dado de catálogo). Verde escuro `Primary` no Switch ativo.
4. Animações: `AnimatedVisibility` com `expandVertically() + fadeIn()` / `shrinkVertically() + fadeOut()`.
5. Estado desabilitado: `enabled = !saving` em todos os novos controles, igual aos existentes.
6. O toggle NÃO aparece em modo edição (`isEditing`).

---

## Verificação pós-implementação

1. Compilar: `gradlew.bat :app:assembleDebug`; testes: `gradlew.bat :app:testDebugUnitTest`.
2. Manual: ligar o toggle → seção expande com chips/frequência/dia; clicar em "Netflix" → descrição vira "Netflix", categoria "Entretenimento", toggle ON com "Mensal".
3. Salvar com recorrência → snackbar imediato, transação aparece no Histórico E a recorrência aparece na tela de Recorrências (verificar via listagem existente).
4. Fechar/reabrir o app (catch-up do Worker) → nenhuma duplicata; na data devida, o Worker gera a transação automática.
