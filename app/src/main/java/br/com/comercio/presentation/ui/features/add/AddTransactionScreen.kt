package br.com.comercio.presentation.ui.features.add

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import br.com.comercio.data.model.TransactionType
import br.com.comercio.presentation.theme.OnPrimary
import br.com.comercio.presentation.ui.features.add.components.CategoryDropdown
import br.com.comercio.presentation.ui.features.add.components.FormTextField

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
    onSubmit: () -> Unit,
    isEditing: Boolean = false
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
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = if (isEditing) "Editar transação" else "Nova transação",
                style = MaterialTheme.typography.headlineSmall
            )
            TransactionTypeSelector(
                selected = formState.type,
                onSelect = onTypeSelected,
                enabled = !saving
            )
            FormTextField(
                value = formState.amountText,
                onValueChange = onAmountChanged,
                label = "Valor",
                errorMessage = amountError,
                keyboardType = KeyboardType.Decimal,
                leadingIcon = Icons.Filled.AttachMoney,
                prefixText = "R$"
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
                leadingIcon = Icons.Filled.Edit
            )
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
                Text(if (isEditing) "Atualizar" else "Salvar")
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}
