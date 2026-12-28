package br.com.comercio.presentation.ui.features.metrics

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.com.comercio.presentation.theme.LocalPrivacyMode
import br.com.comercio.presentation.theme.comercioColors
import br.com.comercio.presentation.ui.common.categoryIconFor
import br.com.comercio.presentation.ui.common.formatCurrency
import java.math.BigDecimal

private val DarkAmberAccent = Color(0xFFF59E0B)
private val DarkAmberText = Color(0xFFFBBF24)
private val DarkAmberContainer = Color(0xFF2C220D)

private val LightAmberAccent = Color(0xFFD97706)
private val LightAmberText = Color(0xFFB45309)
private val LightAmberContainer = Color(0xFFFEF3C7)

private data class BudgetStatusPalette(
    val barColor: Color,
    val textColor: Color,
    val containerColor: Color
)

@Composable
private fun budgetStatusPalette(status: BudgetStatus): BudgetStatusPalette {
    val semanticColors = MaterialTheme.comercioColors
    val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    return when (status) {
        BudgetStatus.OK -> BudgetStatusPalette(
            barColor = semanticColors.income,
            textColor = semanticColors.incomeText,
            containerColor = semanticColors.incomeContainer
        )
        BudgetStatus.WARNING -> BudgetStatusPalette(
            barColor = if (isDarkSurface) DarkAmberAccent else LightAmberAccent,
            textColor = if (isDarkSurface) DarkAmberText else LightAmberText,
            containerColor = if (isDarkSurface) DarkAmberContainer else LightAmberContainer
        )
        BudgetStatus.EXCEEDED -> BudgetStatusPalette(
            barColor = semanticColors.expense,
            textColor = semanticColors.expenseText,
            containerColor = semanticColors.expenseContainer
        )
    }
}

@Composable
internal fun BudgetSection(
    budgets: List<CategoryBudgetProgress>,
    currentMonthLabel: String,
    onAddClick: () -> Unit,
    onEditClick: (CategoryBudgetProgress) -> Unit,
    modifier: Modifier = Modifier
) {
    val semanticColors = MaterialTheme.comercioColors
    val privacyMode = LocalPrivacyMode.current

    val exceededCount = remember(budgets) {
        budgets.count { it.status == BudgetStatus.EXCEEDED }
    }
    val warningCount = remember(budgets) {
        budgets.count { it.status == BudgetStatus.WARNING }
    }
    val totalSpentAmount = remember(budgets) {
        BigDecimal.valueOf(budgets.sumOf { it.spentCents }, 2)
    }
    val totalLimitAmount = remember(budgets) {
        BigDecimal.valueOf(budgets.sumOf { it.limitCents }, 2)
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, semanticColors.cardBorder),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Orçamentos mensais",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (currentMonthLabel.isNotBlank()) {
                            "Gastos de $currentMonthLabel por categoria"
                        } else {
                            "Acompanhe limites de gasto no mês atual"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                FilledTonalButton(
                    onClick = onAddClick,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Novo",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (exceededCount > 0 || warningCount > 0) {
                BudgetAlertsSummaryBanner(
                    exceededCount = exceededCount,
                    warningCount = warningCount
                )
            }

            if (budgets.isEmpty()) {
                EmptyBudgetsContent(onAddClick = onAddClick)
            } else {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = semanticColors.subtleSurface,
                    border = BorderStroke(1.dp, semanticColors.cardBorder.copy(alpha = 0.65f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Total planejado (${budgets.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${formatCurrency(totalSpentAmount, privacyMode)} / ${formatCurrency(totalLimitAmount, privacyMode)}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    budgets.forEachIndexed { index, item ->
                        if (index > 0) {
                            HorizontalDivider(
                                color = semanticColors.cardBorder.copy(alpha = 0.45f)
                            )
                        }
                        CategoryBudgetRow(
                            item = item,
                            privacyMode = privacyMode,
                            onClick = { onEditClick(item) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BudgetAlertsSummaryBanner(
    exceededCount: Int,
    warningCount: Int
) {
    val status = if (exceededCount > 0) BudgetStatus.EXCEEDED else BudgetStatus.WARNING
    val palette = budgetStatusPalette(status)
    val message = buildString {
        if (exceededCount > 0) {
            append(
                if (exceededCount == 1) "1 categoria estourou o limite"
                else "$exceededCount categorias estouraram o limite"
            )
        }
        if (warningCount > 0) {
            if (isNotEmpty()) append(" • ")
            append(
                if (warningCount == 1) "1 categoria acima de 80%"
                else "$warningCount categorias acima de 80%"
            )
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = palette.containerColor,
        border = BorderStroke(1.dp, palette.barColor.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (exceededCount > 0) {
                    Icons.Filled.ErrorOutline
                } else {
                    Icons.Filled.WarningAmber
                },
                contentDescription = null,
                tint = palette.textColor,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.textColor
            )
        }
    }
}

@Composable
private fun EmptyBudgetsContent(
    onAddClick: () -> Unit
) {
    val semanticColors = MaterialTheme.comercioColors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onAddClick),
        shape = RoundedCornerShape(16.dp),
        color = semanticColors.subtleSurface,
        border = BorderStroke(1.dp, semanticColors.cardBorder.copy(alpha = 0.7f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(semanticColors.accentIndigo.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.AccountBalanceWallet,
                    contentDescription = null,
                    tint = semanticColors.accentIndigo,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Nenhum orçamento configurado",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Defina um teto mensal por categoria para receber alertas ao atingir 80% ou estourar o limite.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun CategoryBudgetRow(
    item: CategoryBudgetProgress,
    privacyMode: Boolean,
    onClick: () -> Unit
) {
    val semanticColors = MaterialTheme.comercioColors
    val palette = budgetStatusPalette(item.status)
    val animatedProgress by animateFloatAsState(
        targetValue = item.progressFraction.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "budgetProgressBar"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(palette.containerColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = categoryIconFor(item.category),
                    contentDescription = null,
                    tint = palette.textColor,
                    modifier = Modifier.size(19.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.category,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${formatCurrency(item.spentAmount, privacyMode)} de ${formatCurrency(item.limitAmount, privacyMode)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = palette.containerColor
            ) {
                Text(
                    text = CategoryBudgetProgressMapper.formatBudgetPercentage(item.percentage),
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.textColor
                )
            }

            IconButton(
                onClick = onClick,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Edit,
                    contentDescription = "Editar orçamento de ${item.category}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(17.dp)
                )
            }
        }

        // Colored progress bar track & fill
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(semanticColors.subtleSurface)
        ) {
            if (animatedProgress > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedProgress.coerceAtLeast(0.02f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(999.dp))
                        .background(palette.barColor)
                )
            }
        }

        // Status / alert feedback line
        when (item.status) {
            BudgetStatus.OK -> {
                Text(
                    text = "Restam ${formatCurrency(item.remainingAmount, privacyMode)} no mês",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            BudgetStatus.WARNING -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.WarningAmber,
                        contentDescription = null,
                        tint = palette.textColor,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Atenção: restam ${formatCurrency(item.remainingAmount, privacyMode)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textColor
                    )
                }
            }
            BudgetStatus.EXCEEDED -> {
                val alertText = if (item.remainingCents < 0L) {
                    "Limite estourado em ${formatCurrency(item.exceededAmount, privacyMode)}"
                } else {
                    "Limite mensal atingido (100%)"
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ErrorOutline,
                        contentDescription = null,
                        tint = palette.textColor,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = alertText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textColor
                    )
                }
            }
        }
    }
}
