package br.com.comercio.presentation.ui.features.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.com.comercio.data.model.TransactionEntity
import br.com.comercio.data.model.TransactionType
import br.com.comercio.presentation.theme.comercioColors
import br.com.comercio.presentation.ui.common.categoryIconFor
import br.com.comercio.presentation.theme.LocalPrivacyMode
import br.com.comercio.presentation.ui.common.formatCurrency
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val ptBrLocale = Locale.forLanguageTag("pt-BR")

@Composable
fun RecentTransactionsFeed(
    transactions: List<TransactionEntity>,
    modifier: Modifier = Modifier
) {
    val semanticColors = MaterialTheme.comercioColors
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val iconCircleColor = if (isDark) {
        Color(0xFF171C3A)
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, semanticColors.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Hoje / Recentes",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (transactions.isNotEmpty()) {
                    Text(
                        text = "Últimos ${transactions.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (transactions.isEmpty()) {
                Text(
                    text = "Nenhum lançamento recente. Use + Entrada ou - Saída para registrar.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            } else {
                transactions.forEachIndexed { index, transaction ->
                    if (index > 0) {
                        HorizontalDivider(
                            color = semanticColors.cardBorder,
                            thickness = 1.dp
                        )
                    }
                    RecentTransactionRow(
                        transaction = transaction,
                        iconCircleColor = iconCircleColor,
                        cardSurfaceColor = MaterialTheme.colorScheme.surface,
                        cardBorderColor = semanticColors.cardBorder,
                        incomeColor = semanticColors.income,
                        expenseColor = semanticColors.expense,
                        incomeTextColor = semanticColors.incomeText,
                        expenseTextColor = semanticColors.expenseText
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentTransactionRow(
    transaction: TransactionEntity,
    iconCircleColor: Color,
    cardSurfaceColor: Color,
    cardBorderColor: Color,
    incomeColor: Color,
    expenseColor: Color,
    incomeTextColor: Color,
    expenseTextColor: Color
) {
    val isIncome = transaction.type == TransactionType.INCOME
    val statusDotColor = if (isIncome) incomeColor else expenseColor
    val amountColor = if (isIncome) incomeTextColor else expenseTextColor
    val signPrefix = if (isIncome) "+" else "-"
    val subtitle = transaction.description
        .trim()
        .ifEmpty { if (isIncome) "Entrada" else "Saída" }
    val timeLabel = formatRecentTimestamp(transaction.timestamp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(44.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .background(color = iconCircleColor, shape = CircleShape)
                    .border(width = 1.dp, color = cardBorderColor, shape = CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = categoryIconFor(transaction.category),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(12.dp)
                    .background(color = cardSurfaceColor, shape = CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(color = statusDotColor, shape = CircleShape)
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = transaction.category,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "$signPrefix${formatCurrency(transaction.amount, LocalPrivacyMode.current)}",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = amountColor,
                maxLines = 1
            )
            Text(
                text = timeLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

internal fun formatRecentTimestamp(
    timestampMillis: Long,
    referenceMillis: Long = System.currentTimeMillis()
): String {
    val targetCalendar = Calendar.getInstance().apply { timeInMillis = timestampMillis }
    val referenceCalendar = Calendar.getInstance().apply { timeInMillis = referenceMillis }
    val timeFormatter = SimpleDateFormat("HH:mm", ptBrLocale)
    val timeText = timeFormatter.format(Date(timestampMillis))

    if (isSameDay(targetCalendar, referenceCalendar)) {
        return timeText
    }

    val yesterdayCalendar = (referenceCalendar.clone() as Calendar).apply {
        add(Calendar.DAY_OF_YEAR, -1)
    }
    if (isSameDay(targetCalendar, yesterdayCalendar)) {
        return "Ontem · $timeText"
    }

    val dateFormatter = SimpleDateFormat("dd/MM", ptBrLocale)
    val dateText = dateFormatter.format(Date(timestampMillis))
    return "$dateText · $timeText"
}

private fun isSameDay(first: Calendar, second: Calendar): Boolean =
    first.get(Calendar.YEAR) == second.get(Calendar.YEAR) &&
        first.get(Calendar.DAY_OF_YEAR) == second.get(Calendar.DAY_OF_YEAR)
