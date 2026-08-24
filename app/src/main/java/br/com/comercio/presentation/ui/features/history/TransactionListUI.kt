package br.com.comercio.presentation.ui.features.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.com.comercio.data.model.TransactionType
import br.com.comercio.domain.model.TransactionListItem
import br.com.comercio.presentation.theme.Expense
import br.com.comercio.presentation.theme.ExpenseText
import br.com.comercio.presentation.theme.Income
import br.com.comercio.presentation.theme.IncomeText
import br.com.comercio.presentation.ui.common.formatCurrency
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun TransactionListUI(
    groups: Map<String, List<TransactionListItem>>,
    onEdit: (String) -> Unit,
    onDelete: (TransactionListItem) -> Unit,
    onConfirmProjection: (TransactionListItem) -> Unit
) {
    LazyColumn {
        groups.forEach { (dateLabel, items) ->
            stickyHeader(key = "group-$dateLabel") {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp
                ) {
                    Text(
                        text = dateLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
            items(items, key = { it.transaction.id }) { item ->
                TransactionItemRow(
                    item = item,
                    onEdit = { onEdit(item.transaction.id) },
                    onDelete = { onDelete(item) },
                    onConfirmProjection = { onConfirmProjection(item) }
                )
            }
        }
    }
}

@Composable
private fun TransactionItemRow(
    item: TransactionListItem,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onConfirmProjection: () -> Unit
) {
    val isProjected = item.isProjected
    val transaction = item.transaction
    val isIncome = transaction.type == TransactionType.INCOME
    val accent = if (isIncome) Income else Expense
    val valueColor = if (isIncome) IncomeText else ExpenseText
    val icon = categoryIcon(transaction.type, transaction.category)
    val borderAlpha = if (isProjected) 0.4f else 1f

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = accent.copy(alpha = borderAlpha),
                contentColor = Color.White,
                shape = CircleShape,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(imageVector = icon, contentDescription = null)
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = transaction.category,
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f)
                    )
                    if (isProjected) {
                        Text(
                            text = "previsto",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                }
                Text(
                    text = transaction.description.ifBlank { "Sem descricao" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = borderAlpha),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${if (isIncome) "+" else "-"} ${formatCurrency(transaction.amount)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = valueColor.copy(alpha = borderAlpha),
                    textAlign = TextAlign.End
                )
                if (isProjected) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        TextButton(
                            onClick = onConfirmProjection,
                            contentPadding = ButtonDefaults.TextButtonContentPadding,
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            Icon(
                                Icons.Filled.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Confirmar",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(start = 4.dp)
                            )
                        }
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Filled.Delete, "Excluir previsao deste mes", Modifier.size(16.dp))
                        }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        IconButton(onClick = onEdit) {
                            Icon(Icons.Filled.Edit, "Editar", Modifier.size(16.dp))
                        }
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Filled.Delete, "Excluir", Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

private fun categoryIcon(type: TransactionType, category: String): ImageVector {
    val key = category.lowercase().trim()
    return when {
        "contas" in key -> Icons.Filled.Home
        key.contains("venda") -> Icons.Filled.ShoppingCart
        type == TransactionType.INCOME -> Icons.Filled.KeyboardArrowUp
        else -> Icons.Filled.KeyboardArrowDown
    }
}

internal fun friendlyDate(timestamp: Long): String {
    val date = java.util.Calendar.getInstance().apply { timeInMillis = timestamp }
    val today = java.util.Calendar.getInstance()
    val yesterday = java.util.Calendar.getInstance().apply { add(java.util.Calendar.DAY_OF_YEAR, -1) }
    return when {
        dayKey(date) == dayKey(today) -> "Hoje"
        dayKey(date) == dayKey(yesterday) -> "Ontem"
        else -> SimpleDateFormat("dd/MM", Locale.forLanguageTag("pt-BR")).format(date.time)
    }
}

private fun dayKey(calendar: java.util.Calendar): String =
    "${calendar.get(java.util.Calendar.YEAR)}-${calendar.get(java.util.Calendar.DAY_OF_YEAR)}"
