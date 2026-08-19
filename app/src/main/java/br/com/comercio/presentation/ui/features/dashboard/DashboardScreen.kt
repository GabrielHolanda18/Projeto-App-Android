package br.com.comercio.presentation.ui.features.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import br.com.comercio.presentation.ui.common.ErrorView
import br.com.comercio.presentation.ui.common.LoadingView
import br.com.comercio.presentation.ui.common.UiState

@Composable
fun DashboardScreen(uiState: UiState<DashboardData>) {
    when (val state = uiState) {
        UiState.Loading -> LoadingView()
        is UiState.Error -> ErrorView(state.message)
        is UiState.Success -> DashboardContent(state.data)
    }
}

@Composable
private fun DashboardContent(data: DashboardData) {
    LazyColumn(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Resumo financeiro",
                style = MaterialTheme.typography.headlineSmall
            )
        }
        item { DashboardCard("Hoje", data.today) }
        item { DashboardCard("Este mês", data.thisMonth) }
        item { DashboardCard("Este ano", data.thisYear) }
    }
}