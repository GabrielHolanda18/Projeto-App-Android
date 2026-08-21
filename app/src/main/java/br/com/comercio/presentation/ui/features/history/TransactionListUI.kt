package br.com.comercio.presentation.ui.features.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.com.comercio.data.model.TransactionEntity
import br.com.comercio.data.model.TransactionType
import br.com.comercio.presentation.theme.Expense
import br.com.comercio.presentation.theme.ExpenseText
import br.com.comercio.presentation.theme.Income
import br.com.comercio.presentation.theme.IncomeText
import br.com.comercio.presentation.ui.common.formatCurrency
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun TransactionListUI(
    groups: Map<String, List<TransactionEntity>>,
    onEdit: (String) -> Unit,
    onDelete: (TransactionEntity) -> Unit
) {
    LazyColumn {
        groups.forEach { (_, items) ->
            stickyHeader(key = "group-${items.first().timestamp}") {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp
                ) {
                    Text(
                        text = friendlyDate(items.first().timestamp),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
            items(items, key = { it.id }) { transaction ->
                TransactionItem(transaction,
                    onEdit = { onEdit(transaction.id) }, onDelete = { onDelete(transaction) })
            }
        }
    }
}

@Composable
fun TransactionItem(
    transaction: TransactionEntity,
    onEdit: () -> Unit, onDelete: () -> Unit
) {
    val isIncome = transaction.type == TransactionType.INCOME
    val accent = if (isIncome) Income else Expense
    val valueColor = if (isIncome) IncomeText else ExpenseText
    val icon = categoryIcon(transaction.type, transaction.category)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            color = accent,
            contentColor = Color.White,
            shape = CircleShape,
            modifier = Modifier.size(40.dp)
        ) {
            androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                Icon(imageVector = icon, contentDescription = null)
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = transaction.category,
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                text = transaction.description.ifBlank { "Sem descrição" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(signPrefix(isIncome) + " " + formatCurrency(transaction.amount),
            style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
            color = valueColor, textAlign = TextAlign.End)
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, "Editar", Modifier.size(16.dp)) }
            IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, "Excluir", Modifier.size(16.dp)) }
        }
    }
}

private fun signPrefix(isIncome: Boolean): String = if (isIncome) "+" else "-"

private fun categoryIcon(type: TransactionType, category: String): ImageVector {
    val key = category.lowercase().trim()
    return when {
        "contas" in key -> Icons.Filled.Home
        key.contains("venda") -> Icons.Filled.ShoppingCart
        type == TransactionType.INCOME -> Icons.Filled.KeyboardArrowUp
        else -> Icons.Filled.KeyboardArrowDown
    }
}

private fun friendlyDate(timestamp: Long): String {
    val date = Calendar.getInstance().apply { timeInMillis = timestamp }
    val today = Calendar.getInstance()
    val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
    return when {
        dayKey(date) == dayKey(today) -> "Hoje"
        dayKey(date) == dayKey(yesterday) -> "Ontem"
        else -> SimpleDateFormat("dd/MM", Locale.forLanguageTag("pt-BR")).format(date.time)
    }
}

private fun dayKey(calendar: Calendar): String = "${calendar.get(Calendar.YEAR)}-${calendar.get(Calendar.DAY_OF_YEAR)}"
