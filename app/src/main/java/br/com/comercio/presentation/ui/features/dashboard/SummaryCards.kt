package br.com.comercio.presentation.ui.features.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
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

    // Hero balance card (Mercury / Revolut style)
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, semanticColors.cardBorder),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "SALDO PROJETADO DO MÊS",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = formatCurrency(data.projectedNet),
                style = MaterialTheme.typography.displaySmall,
                color = when {
                    data.projectedNet.signum() < 0 -> semanticColors.expenseText
                    else -> MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1
            )
            Text(
                text = "Considera receitas e despesas recorrentes agendadas",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SummaryCard(
            label = "Entrada",
            icon = Icons.Rounded.ArrowUpward,
            total = data.totalIncome,
            confirmed = data.income,
            predicted = data.projectedIncome,
            accentColor = semanticColors.incomeText,
            badgeContainer = semanticColors.incomeContainer,
            onClick = onIncomeClick,
            modifier = Modifier.weight(1f)
        )
        SummaryCard(
            label = "Saída",
            icon = Icons.Rounded.ArrowDownward,
            total = data.totalExpense,
            confirmed = data.expense,
            predicted = data.projectedExpense,
            accentColor = semanticColors.expenseText,
            badgeContainer = semanticColors.expenseContainer,
            onClick = onExpenseClick,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun SummaryCard(
    label: String,
    icon: ImageVector,
    total: BigDecimal,
    confirmed: BigDecimal,
    predicted: BigDecimal,
    accentColor: Color,
    badgeContainer: Color,
    onClick: () -> Unit,
    modifier: Modifier
) {
    val confirmedProgress = confirmedProgress(confirmed, total)
    val cardBorder = MaterialTheme.comercioColors.cardBorder

    Card(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, cardBorder),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .background(color = badgeContainer, shape = CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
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
                dotColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
            )
            LinearProgressIndicator(
                progress = { confirmedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(50)),
                color = accentColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                strokeCap = StrokeCap.Round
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
                .size(5.dp)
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
