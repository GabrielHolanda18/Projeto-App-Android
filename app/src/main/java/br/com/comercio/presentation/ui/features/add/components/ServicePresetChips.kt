package br.com.comercio.presentation.ui.features.add.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import br.com.comercio.presentation.ui.features.recurring.components.ServicePreset

@Composable
fun ServicePresetChips(
    presets: List<ServicePreset>,
    onPresetSelected: (ServicePreset) -> Unit,
    onCustomSelected: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    LazyRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 2.dp)
    ) {
        item(key = "custom") {
            SuggestionChip(
                label = "Personalizado",
                icon = Icons.Outlined.Add,
                iconColor = MaterialTheme.colorScheme.primary,
                enabled = enabled,
                onClick = onCustomSelected
            )
        }
        items(items = presets, key = { it.name }) { preset ->
            SuggestionChip(
                label = preset.name,
                icon = preset.icon,
                iconColor = preset.brandColor,
                enabled = enabled,
                onClick = { onPresetSelected(preset) }
            )
        }
    }
}

@Composable
private fun SuggestionChip(
    label: String,
    icon: ImageVector,
    iconColor: Color,
    enabled: Boolean,
    onClick: () -> Unit
) {
    AssistChip(
        onClick = onClick,
        enabled = enabled,
        label = { Text(label) },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconColor
            )
        },
        shape = CircleShape,
        colors = AssistChipDefaults.assistChipColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.58f),
            labelColor = MaterialTheme.colorScheme.onSurface,
            leadingIconContentColor = iconColor
        )
    )
}
