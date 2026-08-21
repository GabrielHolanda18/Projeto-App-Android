package br.com.comercio.presentation.ui.features.recurring.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import br.com.comercio.data.model.RecurringFrequency
import br.com.comercio.presentation.theme.DisabledContent
import br.com.comercio.presentation.theme.NeutralOutline
import br.com.comercio.presentation.theme.NeutralSurfaceVariant

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecurringFrequencySelector(
    selected: RecurringFrequency,
    onSelect: (RecurringFrequency) -> Unit,
    enabled: Boolean
) {
    val labels = listOf("Mensal", "Semanal", "Anual")
    Column {
        Text("Frequência", style = MaterialTheme.typography.labelLarge)
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            RecurringFrequency.entries.forEachIndexed { index, frequency ->
                SegmentedButton(
                    selected = selected == frequency,
                    onClick = { onSelect(frequency) },
                    shape = SegmentedButtonDefaults.itemShape(index, labels.size),
                    enabled = enabled,
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        activeContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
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
                    Text(labels[index])
                }
            }
        }
    }
}
