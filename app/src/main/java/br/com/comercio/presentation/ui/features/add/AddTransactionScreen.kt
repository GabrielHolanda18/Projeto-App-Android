package br.com.comercio.presentation.ui.features.add

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import br.com.comercio.data.model.RecurringFrequency
import br.com.comercio.data.model.TransactionType
import br.com.comercio.presentation.theme.comercioColors
import br.com.comercio.presentation.ui.features.add.components.CategoryDropdown
import br.com.comercio.presentation.ui.features.add.components.FormTextField
import br.com.comercio.presentation.ui.features.add.components.FrequencyDropdown
import br.com.comercio.presentation.ui.features.add.components.ServicePresetChips
import br.com.comercio.presentation.ui.features.recurring.RecurringEditStart
import br.com.comercio.presentation.ui.features.recurring.components.DueDaySelector
import br.com.comercio.presentation.ui.features.recurring.components.ServicePreset
import br.com.comercio.presentation.ui.features.recurring.components.ServicePresets
import kotlinx.coroutines.launch

@Composable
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
    onCustomPresetSelected: (TransactionType) -> Unit,
    onSubmit: () -> Unit,
    onRecurringEditScopeSelected: (RecurringEditScope) -> Unit,
    onRecurringEditStartSelected: (RecurringEditStart) -> Unit,
    isEditing: Boolean = false
) {
    val errors = (uiState as? AddTransactionUiState.ValidationError)?.errors.orEmpty()
    val saving = uiState is AddTransactionUiState.Saving
    val scope = rememberCoroutineScope()
    val amountFocusRequester = remember { FocusRequester() }
    val descriptionFocusRequester = remember { FocusRequester() }
    val amountBringIntoViewRequester = remember { BringIntoViewRequester() }
    val descriptionBringIntoViewRequester = remember { BringIntoViewRequester() }
    val amountError = errors.firstNotNullOfOrNull {
        when (it) {
            TransactionValidationError.InvalidAmount -> "Valor inválido"
            TransactionValidationError.AmountMustBePositive -> "Valor deve ser positivo"
            else -> null
        }
    }
    val categoryError = if (errors.any { it == TransactionValidationError.EmptyCategory }) {
        "Categoria obrigatória"
    } else {
        null
    }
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(modifier = Modifier.height(16.dp))
            TransactionTypeSelector(
                selected = formState.type,
                onSelect = onTypeSelected,
                enabled = !saving
            )

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Sugestões rápidas",
                    style = MaterialTheme.typography.labelLarge
                )
                Text(
                    text = "Escolha uma sugestão ou use Personalizado.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ServicePresetChips(
                    presets = if (formState.type == TransactionType.INCOME) {
                        ServicePresets.income
                    } else {
                        ServicePresets.expenses
                    },
                    onPresetSelected = { preset ->
                        onPresetSelected(preset)
                        scope.launch {
                            amountBringIntoViewRequester.bringIntoView()
                            amountFocusRequester.requestFocus()
                        }
                    },
                    onCustomSelected = {
                        onCustomPresetSelected(formState.type)
                        scope.launch {
                            descriptionBringIntoViewRequester.bringIntoView()
                            descriptionFocusRequester.requestFocus()
                        }
                    },
                    enabled = !saving
                )
            }

            FormTextField(
                value = formState.amountText,
                onValueChange = onAmountChanged,
                label = "Valor",
                errorMessage = amountError,
                keyboardType = KeyboardType.Decimal,
                leadingIcon = Icons.Filled.AttachMoney,
                prefixText = "R$",
                modifier = Modifier
                    .bringIntoViewRequester(amountBringIntoViewRequester)
                    .focusRequester(amountFocusRequester)
            )
            CategoryDropdown(
                value = formState.categoryText,
                onValueChange = onCategoryChanged,
                categories = categories,
                onAddCategory = onAddCategory,
                errorMessage = categoryError
            )
            FormTextField(
                value = formState.descriptionText,
                onValueChange = onDescriptionChanged,
                label = "Descrição (opcional)",
                imeAction = ImeAction.Done,
                singleLine = false,
                leadingIcon = Icons.Filled.Edit,
                modifier = Modifier
                    .bringIntoViewRequester(descriptionBringIntoViewRequester)
                    .focusRequester(descriptionFocusRequester)
            )

            RecurringToggle(
                checked = formState.isRecurring,
                onCheckedChange = onRecurringChanged,
                enabled = !saving
            )

            AnimatedVisibility(
                visible = formState.isRecurring,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    FrequencyDropdown(
                        selected = formState.frequency,
                        onSelect = onFrequencyChanged,
                        errorMessage = dueMonthError
                    )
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
        }

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = onSubmit,
            enabled = !saving,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(54.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            if (saving) {
                CircularProgressIndicator(
                    modifier = Modifier.height(24.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            } else {
                Text(
                    text = if (isEditing) "Atualizar" else "Salvar",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
    }

    if (uiState is AddTransactionUiState.AwaitingRecurringEditChoice) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text("Editar recorrência") },
            text = {
                Text("Você quer alterar somente este lançamento ou também os próximos lançamentos da recorrência?")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRecurringEditScopeSelected(RecurringEditScope.THIS_AND_FUTURE)
                    }
                ) {
                    Text("Esta recorrência e os próximos")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        onRecurringEditScopeSelected(RecurringEditScope.THIS_TRANSACTION)
                    }
                ) {
                    Text("Apenas este lançamento")
                }
            }
        )
    }

    if (uiState is AddTransactionUiState.AwaitingRecurringEditStart) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text("Quando aplicar a alteração?") },
            text = {
                Text("Escolha quando o novo valor e as novas regras devem começar a valer.")
            },
            confirmButton = {
                TextButton(onClick = {
                    onRecurringEditStartSelected(RecurringEditStart.CURRENT_MONTH)
                }) { Text("Mês atual") }
            },
            dismissButton = {
                TextButton(onClick = {
                    onRecurringEditStartSelected(RecurringEditStart.NEXT_MONTH)
                }) { Text("Próximo mês") }
            }
        )
    }
}

@Composable
private fun RecurringToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean
) {
    val cardBorder = MaterialTheme.comercioColors.cardBorder
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (checked) MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                else cardBorder,
                shape = RoundedCornerShape(18.dp)
            )
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 16.dp, vertical = 14.dp),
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
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary
            )
        )
    }
}
