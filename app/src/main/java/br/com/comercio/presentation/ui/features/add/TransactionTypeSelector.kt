package br.com.comercio.presentation.ui.features.add

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import br.com.comercio.data.model.TransactionType
import br.com.comercio.presentation.theme.DisabledContent
import br.com.comercio.presentation.theme.comercioColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionTypeSelector(
    selected: TransactionType,
    onSelect: (TransactionType) -> Unit,
    enabled: Boolean
) {
    val semanticColors = MaterialTheme.comercioColors
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        TransactionType.entries.forEachIndexed { index, type ->
            val isIncome = type == TransactionType.INCOME
            SegmentedButton(
                selected = selected == type,
                onClick = { onSelect(type) },
                shape = SegmentedButtonDefaults.itemShape(
                    index = index,
                    count = TransactionType.entries.size
                ),
                enabled = enabled,
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = if (isIncome) semanticColors.incomeContainer else semanticColors.expenseContainer,
                    activeContentColor = if (isIncome) semanticColors.onIncomeContainer else semanticColors.onExpenseContainer,
                    activeBorderColor = if (isIncome) semanticColors.income else semanticColors.expense,
                    inactiveContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    inactiveBorderColor = MaterialTheme.colorScheme.outline,
                    disabledActiveContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    disabledActiveContentColor = DisabledContent,
                    disabledActiveBorderColor = MaterialTheme.colorScheme.outline,
                    disabledInactiveContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    disabledInactiveContentColor = DisabledContent,
                    disabledInactiveBorderColor = MaterialTheme.colorScheme.outline
                )
            ) {
                Text(if (isIncome) "Entrada" else "Saída")
            }
        }
    }
}
