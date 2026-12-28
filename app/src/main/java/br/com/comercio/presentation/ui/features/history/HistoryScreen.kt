package br.com.comercio.presentation.ui.features.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import br.com.comercio.domain.model.TransactionListItem
import br.com.comercio.presentation.ui.common.MonthPeriod
import br.com.comercio.presentation.ui.common.UiState
import br.com.comercio.presentation.ui.features.dashboard.PeriodTabRow

@Composable
fun HistoryScreen(
    uiState: UiState<Map<String, List<TransactionListItem>>>,
    selectedPeriod: MonthPeriod,
    canLoadMore: Boolean,
    onPeriodSelected: (MonthPeriod) -> Unit,
    onLoadMore: () -> Unit,
    onEditTransaction: (String) -> Unit,
    onDeleteTransaction: (TransactionListItem) -> Unit,
    onConfirmProjection: (TransactionListItem) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            PeriodTabRow(
                periods = MonthPeriod.entries.toList(),
                selectedIndex = selectedPeriod.ordinal,
                onPeriodSelected = onPeriodSelected
            )
        }
        when (uiState) {
            is UiState.Loading -> { /* shimmer */ }
            is UiState.Error -> Text(
                text = uiState.message,
                modifier = Modifier.padding(16.dp),
                color = MaterialTheme.colorScheme.error
            )
            is UiState.Success -> {
                val grouped = uiState.data
                if (grouped.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Nenhum lançamento encontrado",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    TransactionListUI(
                        groups = grouped,
                        canLoadMore = canLoadMore,
                        onLoadMore = onLoadMore,
                        onEdit = onEditTransaction,
                        onDelete = onDeleteTransaction,
                        onConfirmProjection = onConfirmProjection
                    )
                }
            }
        }
    }
}
