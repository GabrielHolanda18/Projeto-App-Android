package br.com.comercio.presentation.ui.features.dashboard

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.com.comercio.presentation.theme.comercioColors
import br.com.comercio.presentation.ui.common.formatCurrency
import java.math.BigDecimal
import java.math.RoundingMode

@Composable
fun SummaryCards(
    data: DashboardData,
    onIncomeClick: () -> Unit,
    onExpenseClick: () -> Unit
) {
    val semanticColors = MaterialTheme.comercioColors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SummaryCard(
            label = "Entrada",
            total = data.totalIncome,
            confirmed = data.income,
            predicted = data.projectedIncome,
            accentColor = semanticColors.incomeText,
            containerColor = semanticColors.incomeContainer,
            onClick = onIncomeClick,
            modifier = Modifier.weight(1f)
        )
        SummaryCard(
            label = "Saída",
            total = data.totalExpense,
            confirmed = data.expense,
            predicted = data.projectedExpense,
            accentColor = semanticColors.expenseText,
            containerColor = semanticColors.expenseContainer,
            onClick = onExpenseClick,
            modifier = Modifier.weight(1f)
        )
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
        ),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Saldo projetado do mês",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Text(
                text = formatCurrency(data.projectedNet),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = if (data.projectedNet.signum() >= 0) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    semanticColors.expenseText
                }
            )
            Text(
                text = "Considera receitas e despesas recorrentes agendadas",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@Composable
private fun SummaryCard(
    label: String,
    total: BigDecimal,
    confirmed: BigDecimal,
    predicted: BigDecimal,
    accentColor: Color,
    containerColor: Color,
    onClick: () -> Unit,
    modifier: Modifier
) {
    val confirmedProgress = confirmedProgress(confirmed, total)

    Card(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(width = 1.dp, color = accentColor.copy(alpha = 0.35f)),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = formatCurrency(total),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = accentColor,
                maxLines = 1
            )
            AmountStatusLine(
                label = "Confirmado",
                amount = confirmed,
                dotColor = accentColor
            )
            AmountStatusLine(
                label = "Previsto",
                amount = predicted,
                dotColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.48f)
            )
            LinearProgressIndicator(
                progress = { confirmedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                color = accentColor,
                trackColor = accentColor.copy(alpha = 0.16f)
            )
        }
    }
}

@Composable
private fun AmountStatusLine(
    label: String,
    amount: BigDecimal,
    dotColor: Color
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .background(color = dotColor, shape = CircleShape)
        )
        Text(
            text = "$label: ${formatCurrency(amount)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.padding(start = 6.dp)
        )
    }
}

private fun confirmedProgress(confirmed: BigDecimal, total: BigDecimal): Float {
    if (total.signum() <= 0) return 0f
    return confirmed
        .divide(total, 4, RoundingMode.HALF_UP)
        .toFloat()
        .coerceIn(0f, 1f)
}
