package br.com.comercio.presentation.ui.features.recurring.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import br.com.comercio.data.model.RecurringFrequency
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DueDaySelector(
    frequency: RecurringFrequency,
    dueDay: Int,
    dueMonth: Int?,
    onDueDayChanged: (Int) -> Unit,
    onDueMonthChanged: (Int) -> Unit,
    modifier: Modifier = Modifier,
    errorMessage: String? = null
) {
    when (frequency) {
        RecurringFrequency.MONTHLY -> {
            Column(modifier = modifier) {
                Text("Dia do vencimento", style = MaterialTheme.typography.labelLarge)
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp)
                ) {
                    items((1..31).toList()) { day ->
                        FilterChip(
                            selected = dueDay == day,
                            onClick = { onDueDayChanged(day) },
                            label = { Text("$day") }
                        )
                    }
                }
                Text(
                    "Dias 29–31 caem no último dia do mês",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ErrorMessage(errorMessage)
            }
        }
        RecurringFrequency.ANNUAL -> {
            Column(modifier = modifier) {
                val months = listOf(
                    "Janeiro", "Fevereiro", "Março", "Abril", "Maio", "Junho",
                    "Julho", "Agosto", "Setembro", "Outubro", "Novembro", "Dezembro"
                )
                var monthExpanded by remember { mutableStateOf(false) }
                ExposedDropdownMenuBox(
                    expanded = monthExpanded,
                    onExpandedChange = { monthExpanded = it }
                ) {
                    OutlinedTextField(
                        value = months.getOrElse((dueMonth ?: 1) - 1) { "Janeiro" },
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Mês") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = monthExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = monthExpanded,
                        onDismissRequest = { monthExpanded = false }
                    ) {
                        months.forEachIndexed { index, name ->
                            DropdownMenuItem(
                                text = { Text(name) },
                                onClick = {
                                    onDueMonthChanged(index + 1)
                                    monthExpanded = false
                                }
                            )
                        }
                    }
                }
                Text("Dia do vencimento", style = MaterialTheme.typography.labelLarge)
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp)
                ) {
                    items((1..31).toList()) { day ->
                        FilterChip(
                            selected = dueDay == day,
                            onClick = { onDueDayChanged(day) },
                            label = { Text("$day") }
                        )
                    }
                }
                ErrorMessage(errorMessage)
            }
        }
        RecurringFrequency.WEEKLY -> {
            Column(modifier = modifier) {
                val dayNames = listOf("Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb")
                val calendarDays = listOf(
                    Calendar.SUNDAY, Calendar.MONDAY, Calendar.TUESDAY,
                    Calendar.WEDNESDAY, Calendar.THURSDAY, Calendar.FRIDAY, Calendar.SATURDAY
                )
                Text("Dia da semana", style = MaterialTheme.typography.labelLarge)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    calendarDays.forEachIndexed { index, day ->
                        SegmentedButton(
                            selected = dueDay == day,
                            onClick = { onDueDayChanged(day) },
                            shape = SegmentedButtonDefaults.itemShape(index, calendarDays.size)
                        ) {
                            Text(dayNames[index])
                        }
                    }
                }
                ErrorMessage(errorMessage)
            }
        }
    }
}

@Composable
private fun ErrorMessage(message: String?) {
    if (message != null) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error
        )
    }
}
