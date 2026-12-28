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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import br.com.comercio.data.model.RecurringFrequency
import br.com.comercio.data.model.TransactionType
import br.com.comercio.presentation.theme.comercioColors
import br.com.comercio.presentation.ui.features.add.components.AmountDisplay
import br.com.comercio.presentation.ui.features.add.components.AmountKeypad
import br.com.comercio.presentation.ui.features.add.components.CategoryDropdown
import br.com.comercio.presentation.ui.features.add.components.FormTextField
import br.com.comercio.presentation.ui.features.add.components.FrequencyDropdown
import br.com.comercio.presentation.ui.features.add.components.ReceiptScanSection
import br.com.comercio.presentation.ui.features.add.components.ReceiptSourceDialog
import br.com.comercio.presentation.ui.features.add.components.ServicePresetChips
import br.com.comercio.presentation.ui.features.add.components.applyAmountKeypadKey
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
    isEditing: Boolean = false,
    ocrState: ReceiptOcrState = ReceiptOcrState.Idle,
    onScanFromCamera: () -> Unit = {},
    onScanFromGallery: () -> Unit = {},
    onDismissOcrStatus: () -> Unit = {},
    onClearReceiptDate: () -> Unit = {}
) {
    val errors = (uiState as? AddTransactionUiState.ValidationError)?.errors.orEmpty()
    val saving = uiState is AddTransactionUiState.Saving
    val scanning = ocrState is ReceiptOcrState.Scanning
    val busy = saving || scanning
    var showReceiptSourceDialog by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val focusManager = LocalFocusManager.current
    val descriptionFocusRequester = remember { FocusRequester() }
    val descriptionBringIntoViewRequester = remember { BringIntoViewRequester() }
    val semanticColors = MaterialTheme.comercioColors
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
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            TransactionTypeSelector(
                selected = formState.type,
                onSelect = { type ->
                    focusManager.clearFocus()
                    onTypeSelected(type)
                },
                enabled = !busy
            )

            ReceiptScanSection(
                ocrState = ocrState,
                receiptDateMillis = formState.receiptDateMillis,
                enabled = !saving,
                onScanClick = {
                    focusManager.clearFocus()
                    showReceiptSourceDialog = true
                },
                onDismissStatus = onDismissOcrStatus,
                onClearReceiptDate = onClearReceiptDate
            )

            AmountDisplay(
                amountText = formState.amountText,
                type = formState.type,
                errorMessage = amountError
            )

            AmountKeypad(
                enabled = !busy,
                onKeyPress = { key ->
                    focusManager.clearFocus()
                    val updated = applyAmountKeypadKey(formState.amountText, key)
                    if (updated != formState.amountText) {
                        onAmountChanged(updated)
                    }
                }
            )

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Sugestões rápidas",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                ServicePresetChips(
                    presets = if (formState.type == TransactionType.INCOME) {
                        ServicePresets.income
                    } else {
                        ServicePresets.expenses
                    },
                    onPresetSelected = { preset ->
                        focusManager.clearFocus()
                        onPresetSelected(preset)
                        scope.launch { scrollState.animateScrollTo(0) }
                    },
                    onCustomSelected = {
                        onCustomPresetSelected(formState.type)
                        scope.launch {
                            descriptionBringIntoViewRequester.bringIntoView()
                            descriptionFocusRequester.requestFocus()
                        }
                    },
                    enabled = !busy
                )
            }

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
                enabled = !busy
            )

            AnimatedVisibility(
                visible = formState.isRecurring,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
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

            Spacer(modifier = Modifier.height(8.dp))
        }

        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(color = semanticColors.cardBorder.copy(alpha = 0.6f))
                Button(
                    onClick = {
                        focusManager.clearFocus()
                        onSubmit()
                    },
                    enabled = !busy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = semanticColors.accentIndigo,
                        contentColor = Color.White,
                        disabledContainerColor = semanticColors.accentIndigo.copy(alpha = 0.45f),
                        disabledContentColor = Color.White.copy(alpha = 0.7f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                        .height(54.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    if (saving) {
                        CircularProgressIndicator(
                            modifier = Modifier.height(24.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                    } else {
                        Text(
                            text = if (isEditing) "Atualizar" else "Confirmar",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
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

    if (showReceiptSourceDialog) {
        ReceiptSourceDialog(
            onDismiss = { showReceiptSourceDialog = false },
            onSelectCamera = {
                showReceiptSourceDialog = false
                onScanFromCamera()
            },
            onSelectGallery = {
                showReceiptSourceDialog = false
                onScanFromGallery()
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
    val semanticColors = MaterialTheme.comercioColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (checked) semanticColors.accentIndigo.copy(alpha = 0.7f)
                else semanticColors.cardBorder,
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
                checkedThumbColor = Color.White,
                checkedTrackColor = semanticColors.accentIndigo
            )
        )
    }
}
