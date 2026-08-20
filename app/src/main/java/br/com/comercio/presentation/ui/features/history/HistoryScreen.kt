package br.com.comercio.presentation.ui.features.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import br.com.comercio.data.model.TransactionEntity
import br.com.comercio.presentation.ui.common.ErrorView
import br.com.comercio.presentation.ui.common.LoadingView
import br.com.comercio.presentation.ui.common.UiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(uiState: UiState<List<TransactionEntity>>) {
    var query by remember { mutableStateOf("") }
    when (val state = uiState) {
        UiState.Loading -> LoadingView()
        is UiState.Error -> ErrorView(state.message)
        is UiState.Success -> HistoryContent(
            transactions = state.data,
            query = query,
            onQueryChange = { query = it }
        )
    }
}

@Composable
private fun HistoryContent(
    transactions: List<TransactionEntity>,
    query: String,
    onQueryChange: (String) -> Unit
) {
    val term = query.trim()
    val filtered = if (term.isEmpty()) {
        transactions
    } else {
        transactions.filter {
            it.category.contains(term, ignoreCase = true) ||
                it.description.contains(term, ignoreCase = true)
        }
    }
    val groups = filtered.groupBy { dateKey(it.timestamp) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SearchBarUI(value = query, onValueChange = onQueryChange)
        if (filtered.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = if (transactions.isEmpty()) {
                        "Nenhum lançamento cadastrado"
                    } else {
                        "Nenhum lançamento encontrado"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            TransactionListUI(groups = groups)
        }
    }
}

private val dateKeyFormat: SimpleDateFormat =
    SimpleDateFormat("yyyy-MM-dd", Locale.US)

private fun dateKey(timestamp: Long): String =
    dateKeyFormat.format(Date(timestamp))