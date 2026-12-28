package br.com.comercio.presentation.ui.features.recurring.components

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.com.comercio.presentation.theme.LocalPrivacyMode
import br.com.comercio.presentation.theme.comercioColors
import br.com.comercio.presentation.ui.common.formatCurrency
import br.com.comercio.presentation.ui.features.recurring.RecurringNextDue
import br.com.comercio.presentation.ui.features.recurring.RecurringSummary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun RecurringSummaryCard(
    summary: RecurringSummary,
    modifier: Modifier = Modifier
) {
    val semanticColors = MaterialTheme.comercioColors
    val colorScheme = MaterialTheme.colorScheme

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, semanticColors.cardBorder),
        colors = CardDefaults.cardColors(containerColor = colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(colorScheme.primaryContainer.copy(alpha = 0.55f), colorScheme.surface)
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Total fixo mensal estimado",
                style = MaterialTheme.typography.labelLarge,
                color = colorScheme.onSurfaceVariant
            )
            val privacyMode = LocalPrivacyMode.current
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SummaryAmount(
                    label = "Saídas",
                    value = "− ${formatCurrency(summary.monthlyExpense, privacyMode)}",
                    color = semanticColors.expenseText,
                    modifier = Modifier.weight(1f)
                )
                SummaryAmount(
                    label = "Entradas",
                    value = "+ ${formatCurrency(summary.monthlyIncome, privacyMode)}",
                    color = semanticColors.incomeText,
                    modifier = Modifier.weight(1f)
                )
            }
            HorizontalDivider(color = semanticColors.cardBorder, thickness = 1.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPill(
                    text = "Ativas: ${summary.activeCount}",
                    contentColor = colorScheme.onPrimaryContainer,
                    containerColor = colorScheme.primary.copy(alpha = 0.18f)
                )
                StatusPill(
                    text = "Pausadas: ${summary.pausedCount}",
                    contentColor = colorScheme.onSurfaceVariant,
                    containerColor = colorScheme.onSurfaceVariant.copy(alpha = 0.14f)
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(colorScheme.primary.copy(alpha = 0.15f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.DateRange,
                        contentDescription = null,
                        tint = colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(modifier = Modifier.padding(start = 12.dp)) {
                    Text(
                        text = "Próximo vencimento",
                        style = MaterialTheme.typography.labelMedium,
                        color = colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = nextDueLabel(summary.nextDue),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryAmount(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StatusPill(text: String, contentColor: Color, containerColor: Color) {
    Surface(shape = CircleShape, color = containerColor) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
        )
    }
}

private fun nextDueLabel(nextDue: RecurringNextDue?): String {
    if (nextDue == null) return "Nenhuma recorrência ativa"
    val date = SimpleDateFormat("dd/MM", Locale.forLanguageTag("pt-BR")).format(Date(nextDue.dueAtMillis))
    val relative = when (nextDue.daysUntil) {
        0 -> "hoje"
        1 -> "amanhã"
        else -> "em ${nextDue.daysUntil} dias"
    }
    return "${nextDue.name} • $date ($relative)"
}
