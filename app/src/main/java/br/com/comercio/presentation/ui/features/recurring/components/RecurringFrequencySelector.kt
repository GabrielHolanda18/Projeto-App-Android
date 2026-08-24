package br.com.comercio.presentation.ui.features.recurring.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import br.com.comercio.data.model.RecurringFrequency

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecurringFrequencySelector(
    selected: RecurringFrequency,
    onSelect: (RecurringFrequency) -> Unit,
    enabled: Boolean
) {
    val labels = listOf("Mensal", "Semanal", "Anual")
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Frequência", style = MaterialTheme.typography.labelLarge)
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            RecurringFrequency.entries.forEachIndexed { index, frequency ->
                SegmentedButton(
                    selected = selected == frequency,
                    onClick = { onSelect(frequency) },
                    shape = SegmentedButtonDefaults.itemShape(index, labels.size),
                    enabled = enabled,
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        activeBorderColor = MaterialTheme.colorScheme.primary,
                        inactiveContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        inactiveBorderColor = MaterialTheme.colorScheme.outline,
                        disabledActiveContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        disabledActiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        disabledActiveBorderColor = MaterialTheme.colorScheme.outline,
                        disabledInactiveContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        disabledInactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        disabledInactiveBorderColor = MaterialTheme.colorScheme.outline
                    )
                ) {
                    Text(labels[index])
                }
            }
        }
    }
}
