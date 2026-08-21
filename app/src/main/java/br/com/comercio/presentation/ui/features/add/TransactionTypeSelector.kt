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
import br.com.comercio.presentation.theme.ExpenseContainer
import br.com.comercio.presentation.theme.IncomeContainer
import br.com.comercio.presentation.theme.NeutralOutline
import br.com.comercio.presentation.theme.NeutralSurfaceVariant
import br.com.comercio.presentation.theme.OnExpenseContainer
import br.com.comercio.presentation.theme.OnIncomeContainer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionTypeSelector(
    selected: TransactionType,
    onSelect: (TransactionType) -> Unit,
    enabled: Boolean
) {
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
                    activeContainerColor = if (isIncome) IncomeContainer else ExpenseContainer,
                    activeContentColor = if (isIncome) OnIncomeContainer else OnExpenseContainer,
                    inactiveContainerColor = NeutralSurfaceVariant,
                    inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    disabledActiveContainerColor = NeutralSurfaceVariant,
                    disabledActiveContentColor = DisabledContent,
                    disabledActiveBorderColor = NeutralOutline,
                    disabledInactiveContainerColor = NeutralSurfaceVariant,
                    disabledInactiveContentColor = DisabledContent,
                    disabledInactiveBorderColor = NeutralOutline
                )
            ) {
                Text(if (isIncome) "Entrada" else "Saída")
            }
        }
    }
}
