package br.com.comercio.presentation.ui.features.recurring.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.com.comercio.data.model.RecurringFrequency
import br.com.comercio.data.model.RecurringTransactionEntity
import br.com.comercio.data.model.TransactionType
import br.com.comercio.domain.recurring.RecurringDescription
import br.com.comercio.presentation.theme.IncomeContainer
import br.com.comercio.presentation.theme.IncomeText
import br.com.comercio.presentation.theme.OnIncomeContainer
import br.com.comercio.presentation.theme.ExpenseContainer
import br.com.comercio.presentation.theme.ExpenseText
import br.com.comercio.presentation.theme.OnExpenseContainer
import br.com.comercio.presentation.theme.NeutralSurfaceVariant
import br.com.comercio.presentation.ui.common.formatCurrency

private val WeekDays = mapOf(1 to "Dom", 2 to "Seg", 3 to "Ter", 4 to "Qua", 5 to "Qui", 6 to "Sex", 7 to "Sáb")
private val Months = listOf("Jan", "Fev", "Mar", "Abr", "Mai", "Jun", "Jul", "Ago", "Set", "Out", "Nov", "Dez")

@Composable
fun RecurringItemCard(
    item: RecurringTransactionEntity,
    onToggleActive: () -> Unit,
    onDelete: () -> Unit,
    onEdit: () -> Unit
) {
    val name = RecurringDescription.withoutAutomaticSuffix(item.name)
    val preset = ServicePresets.list.firstOrNull { it.name.equals(name, ignoreCase = true) }
    val icon = preset?.icon ?: Icons.Filled.Autorenew
    val iconColor = preset?.brandColor ?: MaterialTheme.colorScheme.primary
    val isIncome = item.type == TransactionType.INCOME
    val valueColor = if (isIncome) IncomeText else ExpenseText
    val valueContainer = if (isIncome) IncomeContainer else ExpenseContainer
    val valueContentColor = if (isIncome) OnIncomeContainer else OnExpenseContainer
    val valueIcon = if (isIncome) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown
    val typeLabel = if (isIncome) "Entrada" else "Saída"
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (item.active) MaterialTheme.colorScheme.surface
            else MaterialTheme.colorScheme.surfaceVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(iconColor.copy(alpha = 0.12f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = name, tint = iconColor)
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = valueContainer,
                        contentColor = valueContentColor,
                        shape = RoundedCornerShape(50)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(valueIcon, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(
                                text = typeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(start = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = "${if (isIncome) "+" else "−"} ${formatCurrency(item.amount)}",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = valueColor,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
                Text(scheduleLabel(item), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(item.category, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                StatusChip(item.active)
                Switch(checked = item.active, onCheckedChange = { onToggleActive() })
                IconButton(onClick = onEdit) {
                    Icon(Icons.Filled.Edit, contentDescription = "Editar")
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = "Excluir")
                }
            }
        }
    }
}

@Composable
private fun StatusChip(active: Boolean) {
    Surface(
        color = if (active) IncomeContainer else NeutralSurfaceVariant,
        contentColor = if (active) OnIncomeContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        shape = RoundedCornerShape(50)
    ) {
        Text(
            text = if (active) "Ativa" else "Pausada",
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

private fun scheduleLabel(item: RecurringTransactionEntity): String = when (item.frequency) {
    RecurringFrequency.MONTHLY -> "Dia ${item.dueDay}"
    RecurringFrequency.WEEKLY -> "Toda semana: ${WeekDays[item.dueDay] ?: "?"}"
    RecurringFrequency.ANNUAL -> "Anual: ${item.dueDay}/${Months.getOrElse((item.dueMonth ?: 1) - 1) { "?" }}"
}
