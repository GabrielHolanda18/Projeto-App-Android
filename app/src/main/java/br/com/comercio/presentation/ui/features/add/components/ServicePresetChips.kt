package br.com.comercio.presentation.ui.features.add.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import br.com.comercio.presentation.ui.features.recurring.components.ServicePreset
import br.com.comercio.presentation.ui.features.recurring.components.ServicePresets

@Composable
fun ServicePresetChips(
    onPresetSelected: (ServicePreset) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Column(modifier = modifier) {
        Text(
            text = "Serviços populares",
            style = MaterialTheme.typography.labelLarge
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 4.dp)
        ) {
            items(ServicePresets.list, key = { it.name }) { preset ->
                AssistChip(
                    onClick = { onPresetSelected(preset) },
                    enabled = enabled,
                    label = { Text(preset.name) },
                    leadingIcon = {
                        Icon(
                            imageVector = preset.icon,
                            contentDescription = null,
                            tint = preset.brandColor
                        )
                    },
                    colors = AssistChipDefaults.assistChipColors(
                        leadingIconContentColor = preset.brandColor
                    )
                )
            }
        }
    }
}
