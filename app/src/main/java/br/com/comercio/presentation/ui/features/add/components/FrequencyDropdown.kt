package br.com.comercio.presentation.ui.features.add.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import br.com.comercio.data.model.RecurringFrequency

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FrequencyDropdown(
    selected: RecurringFrequency,
    onSelect: (RecurringFrequency) -> Unit,
    modifier: Modifier = Modifier,
    errorMessage: String? = null
) {
    var expanded by remember { mutableStateOf(false) }
    val labels = mapOf(
        RecurringFrequency.MONTHLY to "Mensal",
        RecurringFrequency.WEEKLY to "Semanal",
        RecurringFrequency.ANNUAL to "Anual"
    )

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = modifier
    ) {
        OutlinedTextField(
            value = labels[selected].orEmpty(),
            onValueChange = {},
            readOnly = true,
            label = { Text("Frequência") },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
            shape = RoundedCornerShape(12.dp),
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            isError = errorMessage != null,
            supportingText = { if (errorMessage != null) Text(errorMessage) },
            singleLine = true
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            RecurringFrequency.entries.forEach { frequency ->
                DropdownMenuItem(
                    text = { Text(labels[frequency].orEmpty()) },
                    onClick = {
                        onSelect(frequency)
                        expanded = false
                    }
                )
            }
        }
    }
}
