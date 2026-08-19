package br.com.comercio.presentation.ui.features.add

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import br.com.comercio.data.model.TransactionType
import br.com.comercio.presentation.ui.features.add.components.FormTextField
import br.com.comercio.presentation.theme.OnPrimary

@Composable
fun AddTransactionScreen(
    formState: AddTransactionFormState,
    uiState: AddTransactionUiState,
    onTypeSelected: (TransactionType) -> Unit,
    onAmountChanged: (String) -> Unit,
    onCategoryChanged: (String) -> Unit,
    onDescriptionChanged: (String) -> Unit,
    onSubmit: () -> Unit
) {
    val errors = (uiState as? AddTransactionUiState.ValidationError)?.errors.orEmpty()
    val saving = uiState is AddTransactionUiState.Saving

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
    val descriptionError = if (errors.any { it == TransactionValidationError.EmptyDescription }) {
        "Descrição obrigatória"
    } else {
        null
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .imePadding(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Nova transação",
            style = MaterialTheme.typography.headlineSmall
        )

        TypeSelector(
            selected = formState.type,
            onSelect = onTypeSelected,
            enabled = !saving
        )

        FormTextField(
            value = formState.amountText,
            onValueChange = onAmountChanged,
            label = "Valor",
            errorMessage = amountError,
            keyboardType = KeyboardType.Decimal
        )

        FormTextField(
            value = formState.categoryText,
            onValueChange = onCategoryChanged,
            label = "Categoria",
            errorMessage = categoryError
        )

        FormTextField(
            value = formState.descriptionText,
            onValueChange = onDescriptionChanged,
            label = "Descrição",
            errorMessage = descriptionError,
            imeAction = ImeAction.Done,
            singleLine = false
        )

        Button(
            onClick = onSubmit,
            enabled = !saving,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            if (saving) {
                CircularProgressIndicator(
                    modifier = Modifier.height(24.dp),
                    strokeWidth = 2.dp,
                    color = OnPrimary
                )
            } else {
                Text("Salvar")
            }
        }
    }
}

@Composable
private fun TypeSelector(
    selected: TransactionType,
    onSelect: (TransactionType) -> Unit,
    enabled: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TransactionType.entries.forEach { type ->
            FilterChip(
                selected = selected == type,
                onClick = { onSelect(type) },
                enabled = enabled,
                label = { Text(if (type == TransactionType.INCOME) "Entrada" else "Saída") }
            )
        }
    }
}