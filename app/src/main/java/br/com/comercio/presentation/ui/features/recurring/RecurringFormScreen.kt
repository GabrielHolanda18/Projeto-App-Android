package br.com.comercio.presentation.ui.features.recurring

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Business
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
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
import br.com.comercio.presentation.theme.comercioColors
import br.com.comercio.presentation.ui.features.add.components.CategoryDropdown
import br.com.comercio.presentation.ui.features.add.components.FormTextField
import br.com.comercio.presentation.ui.features.add.components.ServicePresetChips
import br.com.comercio.presentation.ui.features.add.TransactionTypeSelector
import br.com.comercio.presentation.ui.features.recurring.components.DueDaySelector
import br.com.comercio.presentation.ui.features.recurring.components.RecurringFrequencySelector
import br.com.comercio.presentation.ui.features.recurring.components.ServicePreset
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
    onPresetSelected: (ServicePreset) -> Unit,
    onCustomPresetSelected: (TransactionType) -> Unit,
    onSubmit: () -> Unit,
    onInitialOccurrenceSelected: (Boolean) -> Unit,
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
            Spacer(modifier = Modifier.height(24.dp))

            FormSection {
                TransactionTypeSelector(
                    selected = formState.type,
                    onSelect = onTypeChanged,
                    enabled = !saving
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Sugestões rápidas", style = MaterialTheme.typography.labelLarge)
                    Text(
                        "Escolha uma sugestão ou use Personalizado.",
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
                        },
                        enabled = !saving
                    )
                }
            }

            FormSection(title = "Detalhes") {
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
            }

            FormSection(title = "Repetição") {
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
            }

        }

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = onSubmit,
            enabled = !saving,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(56.dp),
            shape = CircleShape
        ) {
            if (saving) {
                CircularProgressIndicator(
                    modifier = Modifier.height(24.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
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

    if (uiState is RecurringUiState.AwaitingInitialOccurrenceChoice) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text("Criar lançamento neste mês?") },
            text = {
                Text(
                    "Você quer registrar o primeiro lançamento agora ou iniciar esta recorrência somente no próximo mês?"
                )
            },
            confirmButton = {
                TextButton(onClick = { onInitialOccurrenceSelected(true) }) {
                    Text("Criar agora")
                }
            },
            dismissButton = {
                TextButton(onClick = { onInitialOccurrenceSelected(false) }) {
                    Text("Começar no próximo mês")
                }
            }
        )
    }
}

@Composable
private fun FormSection(
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.comercioColors.cardBorder),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            title?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.titleMedium
                )
            }
            content()
        }
    }
}
