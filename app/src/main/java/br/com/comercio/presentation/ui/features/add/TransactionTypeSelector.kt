package br.com.comercio.presentation.ui.features.add

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.com.comercio.data.model.TransactionType
import br.com.comercio.presentation.theme.DisabledContent
import br.com.comercio.presentation.theme.comercioColors

private val OrderedTransactionTypes = listOf(
    TransactionType.EXPENSE,
    TransactionType.INCOME
)

@Composable
fun TransactionTypeSelector(
    selected: TransactionType,
    onSelect: (TransactionType) -> Unit,
    enabled: Boolean
) {
    val semanticColors = MaterialTheme.comercioColors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(50),
        color = semanticColors.subtleSurface,
        border = BorderStroke(1.dp, semanticColors.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            OrderedTransactionTypes.forEach { type ->
                val isSelected = selected == type
                val isIncome = type == TransactionType.INCOME
                val accentColor = if (isIncome) semanticColors.income else semanticColors.expense
                val targetContainer = when {
                    !isSelected -> Color.Transparent
                    isIncome -> semanticColors.incomeContainer
                    else -> semanticColors.expenseContainer
                }
                val targetContent = when {
                    !enabled -> DisabledContent
                    !isSelected -> MaterialTheme.colorScheme.onSurfaceVariant
                    isIncome -> semanticColors.incomeText
                    else -> semanticColors.expenseText
                }
                val containerColor by animateColorAsState(
                    targetValue = targetContainer,
                    animationSpec = tween(180),
                    label = "typeSelectorBg"
                )
                val contentColor by animateColorAsState(
                    targetValue = targetContent,
                    animationSpec = tween(180),
                    label = "typeSelectorFg"
                )

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable(enabled = enabled) { onSelect(type) },
                    shape = RoundedCornerShape(50),
                    color = containerColor,
                    border = if (isSelected) {
                        BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
                    } else {
                        null
                    }
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(accentColor)
                            )
                        }
                        Text(
                            text = if (isIncome) "Entrada" else "Saída",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = contentColor
                        )
                    }
                }
            }
        }
    }
}
