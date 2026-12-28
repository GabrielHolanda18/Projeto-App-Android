package br.com.comercio.presentation.ui.features.recurring

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import br.com.comercio.data.model.RecurringTransactionEntity
import br.com.comercio.presentation.ui.features.recurring.components.RecurringItemCard
import br.com.comercio.presentation.ui.features.recurring.components.RecurringSummaryCard

@Composable
fun RecurringScreen(
    items: List<RecurringTransactionEntity>,
    onToggleActive: (String, Boolean) -> Unit,
    onDelete: (String) -> Unit,
    onCreate: () -> Unit,
    onEdit: (String) -> Unit
) {
    var deleteTarget by remember { mutableStateOf<RecurringTransactionEntity?>(null) }
    var hasShownSwipeHint by rememberSaveable { mutableStateOf(false) }
    val swipeHintTargetId = items.firstOrNull()?.id
    val summary = remember(items) { RecurringSummary.from(items) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp)
    ) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp)
        ) {
            item(key = "recurring_summary") {
                RecurringSummaryCard(summary = summary)
            }
            item(key = "recurring_create") {
                Column {
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = onCreate,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Text("Nova recorrência", style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
            if (items.isEmpty()) {
                item(key = "recurring_empty") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            "Nenhuma recorrência cadastrada",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(items, key = { it.id }) { item ->
                    RecurringItemCard(
                        item = item,
                        shouldShowSwipeHint = !hasShownSwipeHint && item.id == swipeHintTargetId,
                        onSwipeHintShown = { hasShownSwipeHint = true },
                        onToggleActive = { onToggleActive(item.id, !item.active) },
                        onDelete = { deleteTarget = item },
                        onEdit = { onEdit(item.id) }
                    )
                }
            }
        }
    }

    deleteTarget?.let { item ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Excluir recorrência") },
            text = { Text("Deseja excluir \"${item.name}\"? Transações já geradas serão preservadas.") },
            confirmButton = {
                TextButton(onClick = {
                    onDelete(item.id)
                    deleteTarget = null
                }) { Text("Excluir") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancelar") }
            }
        )
    }
}
