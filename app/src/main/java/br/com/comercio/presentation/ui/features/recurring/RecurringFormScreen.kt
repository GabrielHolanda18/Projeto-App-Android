package br.com.comercio.presentation.ui.features.recurring

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Business
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import br.com.comercio.data.model.RecurringFrequency
import br.com.comercio.data.model.TransactionType
import br.com.comercio.presentation.theme.OnPrimary
import br.com.comercio.presentation.ui.features.add.components.CategoryDropdown
import br.com.comercio.presentation.ui.features.add.components.FormTextField
import br.com.comercio.presentation.ui.features.add.TransactionTypeSelector
import br.com.comercio.presentation.ui.features.recurring.components.DueDaySelector
import br.com.comercio.presentation.ui.features.recurring.components.RecurringFrequencySelector
import br.com.comercio.presentation.ui.features.recurring.components.ServicePreset
import br.com.comercio.presentation.ui.features.recurring.components.ServicePresetRow
import br.com.comercio.presentation.ui.features.recurring.components.ServicePresets
import kotlinx.coroutines.launch

@Composable
fun RecurringFormScreen(
    formState: RecurringFormState,
    uiState: RecurringUiState,
    categories: List<String>,
    onAddCategory: (String) -> Unit,
    onNameChanged: (String) -> Unit,
    onAmountChanged: (String) -> Unit,
    onCategoryChanged: (String) -> Unit,
    onTypeChanged: (TransactionType) -> Unit,
    onFrequencyChanged: (RecurringFrequency) -> Unit,
    onDueDayChanged: (Int) -> Unit,
    onDueMonthChanged: (Int) -> Unit,
    onCreateInitialOccurrenceChanged: (Boolean) -> Unit,
    onPresetSelected: (ServicePreset) -> Unit,
    onCustomPresetSelected: (TransactionType) -> Unit,
    onSubmit: () -> Unit,
    onEditStartSelected: (RecurringEditStart) -> Unit
) {
    val saving = uiState is RecurringUiState.Saving
    val editing = formState.editingId != null
    val scope = rememberCoroutineScope()
    val nameFocusRequester = remember { FocusRequester() }
    val valueFocusRequester = remember { FocusRequester() }
    val nameBringIntoViewRequester = remember { BringIntoViewRequester() }
    val valueBringIntoViewRequester = remember { BringIntoViewRequester() }

    Column(
        modifier = Modifier
            .fillMaxSize()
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
            Text(
                if (editing) "Editar recorrência" else "Nova recorrência",
                style = MaterialTheme.typography.headlineSmall
            )

            TransactionTypeSelector(
                selected = formState.type,
                onSelect = onTypeChanged,
                enabled = !saving
            )

            Text("Sugestões rápidas", style = MaterialTheme.typography.labelLarge)
            Text(
                "Deslize para ver mais opções ou escolha Personalizado.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            ServicePresetRow(
                presets = if (formState.type == TransactionType.INCOME) {
                    ServicePresets.income
                } else {
                    ServicePresets.expenses
                },
                onPresetSelected = { preset ->
                    onPresetSelected(preset)
                    scope.launch {
                        valueBringIntoViewRequester.bringIntoView()
                        valueFocusRequester.requestFocus()
                    }
                },
                onCustomSelected = {
                    onCustomPresetSelected(formState.type)
                    scope.launch {
                        nameBringIntoViewRequester.bringIntoView()
                        nameFocusRequester.requestFocus()
                    }
                }
            )

            FormTextField(
                value = formState.name,
                onValueChange = onNameChanged,
                label = "Nome da recorrência",
                leadingIcon = Icons.Filled.Business,
                modifier = Modifier
                    .bringIntoViewRequester(nameBringIntoViewRequester)
                    .focusRequester(nameFocusRequester)
            )

            FormTextField(
                value = formState.amountText,
                onValueChange = onAmountChanged,
                label = "Valor",
                keyboardType = KeyboardType.Decimal,
                prefixText = "R$",
                modifier = Modifier
                    .bringIntoViewRequester(valueBringIntoViewRequester)
                    .focusRequester(valueFocusRequester)
            )

            CategoryDropdown(
                value = formState.category,
                onValueChange = onCategoryChanged,
                categories = categories,
                onAddCategory = onAddCategory
            )

            RecurringFrequencySelector(
                selected = formState.frequency,
                onSelect = onFrequencyChanged,
                enabled = !saving
            )

            DueDaySelector(
                frequency = formState.frequency,
                dueDay = formState.dueDay,
                dueMonth = formState.dueMonth,
                onDueDayChanged = onDueDayChanged,
                onDueMonthChanged = onDueMonthChanged
            )

            if (!editing) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Criar o primeiro lançamento agora")
                        Text(
                            "Também registra este valor no histórico de hoje",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = formState.createInitialOccurrence,
                        onCheckedChange = onCreateInitialOccurrenceChanged,
                        enabled = !saving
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
                .height(56.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            if (saving) {
                CircularProgressIndicator(
                    modifier = Modifier.height(24.dp),
                    strokeWidth = 2.dp,
                    color = OnPrimary
                )
            } else {
                Text(if (editing) "Atualizar" else "Salvar")
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }

    if (uiState is RecurringUiState.AwaitingEditStartChoice) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text("Quando aplicar a alteração?") },
            text = {
                Text("Escolha quando o novo valor e as novas regras devem começar a valer.")
            },
            confirmButton = {
                TextButton(onClick = { onEditStartSelected(RecurringEditStart.CURRENT_MONTH) }) {
                    Text("Mês atual")
                }
            },
            dismissButton = {
                TextButton(onClick = { onEditStartSelected(RecurringEditStart.NEXT_MONTH) }) {
                    Text("Próximo mês")
                }
            }
        )
    }
}
