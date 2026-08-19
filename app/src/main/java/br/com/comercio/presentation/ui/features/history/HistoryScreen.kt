package br.com.comercio.presentation.ui.features.history

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import br.com.comercio.data.model.TransactionEntity
import br.com.comercio.presentation.ui.common.ErrorView
import br.com.comercio.presentation.ui.common.LoadingView
import br.com.comercio.presentation.ui.common.TimePeriod
import br.com.comercio.presentation.ui.common.UiState

@Composable
fun HistoryScreen(
    uiState: UiState<List<TransactionEntity>>,
    selectedPeriod: TimePeriod,
    onPeriodSelected: (TimePeriod) -> Unit
) {
    when (val state = uiState) {
        UiState.Loading -> LoadingView()
        is UiState.Error -> ErrorView(state.message)
        is UiState.Success -> HistoryContent(state.data, selectedPeriod, onPeriodSelected)
    }
}

@Composable
private fun HistoryContent(
    transactions: List<TransactionEntity>,
    selectedPeriod: TimePeriod,
    onPeriodSelected: (TimePeriod) -> Unit
) {
    LazyColumn(
        modifier = Modifier.padding(horizontal = 16.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TimePeriod.entries.forEach { period ->
                    FilterChip(
                        selected = selectedPeriod == period,
                        onClick = { onPeriodSelected(period) },
                        label = { Text(period.label()) }
                    )
                }
            }
        }

        if (transactions.isEmpty()) {
            item {
                Text(
                    text = "Sem lançamentos neste período",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            }
        } else {
            items(transactions, key = { it.id }) { transaction ->
                TransactionListItem(transaction)
                HorizontalDivider()
            }
        }
    }
}

private fun TimePeriod.label(): String = when (this) {
    TimePeriod.ALL -> "Tudo"
    TimePeriod.TODAY -> "Hoje"
    TimePeriod.THIS_WEEK -> "Semana"
    TimePeriod.THIS_MONTH -> "Mês"
    TimePeriod.THIS_YEAR -> "Ano"
}