package br.com.comercio.presentation.ui.features.recurring.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.snapTo
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import br.com.comercio.data.model.RecurringFrequency
import br.com.comercio.data.model.RecurringTransactionEntity
import br.com.comercio.data.model.TransactionType
import br.com.comercio.domain.recurring.RecurringDescription
import br.com.comercio.presentation.theme.comercioColors
import br.com.comercio.presentation.ui.common.IconActionButton
import br.com.comercio.presentation.theme.LocalPrivacyMode
import br.com.comercio.presentation.ui.common.formatCurrency
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val WeekDays = mapOf(1 to "Dom", 2 to "Seg", 3 to "Ter", 4 to "Qua", 5 to "Qui", 6 to "Sex", 7 to "Sáb")
private val Months = listOf("Jan", "Fev", "Mar", "Abr", "Mai", "Jun", "Jul", "Ago", "Set", "Out", "Nov", "Dez")

private enum class RecurringCardSwipeValue {
    Closed,
    ActionsRevealed
}

@Composable
fun RecurringItemCard(
    item: RecurringTransactionEntity,
    shouldShowSwipeHint: Boolean,
    onSwipeHintShown: () -> Unit,
    onToggleActive: () -> Unit,
    onDelete: () -> Unit,
    onEdit: () -> Unit
) {
    val semanticColors = MaterialTheme.comercioColors
    val name = RecurringDescription.withoutAutomaticSuffix(item.name)
    val preset = ServicePresets.list.firstOrNull { it.name.equals(name, ignoreCase = true) }
    val icon = preset?.icon ?: Icons.Filled.Autorenew
    val iconColor = preset?.brandColor ?: MaterialTheme.colorScheme.primary
    val isIncome = item.type == TransactionType.INCOME
    val valueColor = if (isIncome) semanticColors.incomeText else semanticColors.expenseText
    val actionWidth = 104.dp
    val actionWidthPx = with(LocalDensity.current) { actionWidth.toPx() }
    val swipeState = remember(item.id) {
        AnchoredDraggableState(RecurringCardSwipeValue.Closed)
    }
    val scope = rememberCoroutineScope()
    var animateSwipeHint by remember { mutableStateOf(false) }
    val hintOffset = animateFloatAsState(
        targetValue = if (animateSwipeHint) -40f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "recurringSwipeHint"
    )
    val actionBackground = MaterialTheme.colorScheme.surfaceVariant
    LaunchedEffect(actionWidthPx, shouldShowSwipeHint) {
        swipeState.updateAnchors(
            DraggableAnchors {
                RecurringCardSwipeValue.Closed at 0f
                RecurringCardSwipeValue.ActionsRevealed at -actionWidthPx
            }
        )
        if (shouldShowSwipeHint) {
            delay(400)
            animateSwipeHint = true
            delay(320)
            animateSwipeHint = false
            onSwipeHintShown()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .wrapContentHeight()
            .clip(RoundedCornerShape(18.dp))
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(actionBackground)
                .padding(end = 12.dp),
            contentAlignment = Alignment.CenterEnd
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconActionButton(
                    imageVector = Icons.Filled.Edit,
                    contentDescription = "Editar recorrência",
                    onClick = {
                        onEdit()
                        scope.launch { swipeState.snapTo(RecurringCardSwipeValue.Closed) }
                    },
                    tint = MaterialTheme.colorScheme.onSurface,
                    containerColor = MaterialTheme.colorScheme.surface,
                    visualSize = 36.dp,
                    iconSize = 18.dp,
                    touchTargetSize = 40.dp,
                    showBorder = true
                )
                IconActionButton(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = "Excluir recorrência",
                    onClick = {
                        onDelete()
                        scope.launch { swipeState.snapTo(RecurringCardSwipeValue.Closed) }
                    },
                    tint = Color.White,
                    containerColor = semanticColors.expense,
                    visualSize = 36.dp,
                    iconSize = 18.dp,
                    touchTargetSize = 40.dp,
                    showBorder = false
                )
            }
        }

        Card(
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(
                width = 1.dp,
                color = semanticColors.cardBorder
            ),
            colors = CardDefaults.cardColors(
                containerColor = if (item.active) MaterialTheme.colorScheme.surface
                else semanticColors.subtleSurface
            ),
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
                .offset {
                    val dragOffset = swipeState.offset.takeIf { !it.isNaN() } ?: 0f
                    val currentHintOffset =
                        if (swipeState.currentValue == RecurringCardSwipeValue.Closed) {
                            hintOffset.value
                        } else {
                            0f
                        }
                    IntOffset(
                        (dragOffset + currentHintOffset).roundToInt(),
                        0
                    )
                }
                .anchoredDraggable(swipeState, orientation = Orientation.Horizontal)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .background(iconColor.copy(alpha = 0.15f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = name, tint = iconColor)
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (item.active) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Text(
                        text = "${scheduleLabel(item)} • ${item.category}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }

                Column(
                    modifier = Modifier.padding(start = 8.dp),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "${if (isIncome) "+" else "−"} ${formatCurrency(item.amount, LocalPrivacyMode.current)}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = valueColor,
                        maxLines = 1
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val statusColor = if (item.active) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant
                        val statusContainer = if (item.active) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.14f)
                        Surface(shape = CircleShape, color = statusContainer) {
                            Text(
                                text = if (item.active) "Ativa" else "Pausada",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = statusColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                        Switch(
                            checked = item.active,
                            onCheckedChange = { onToggleActive() },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                checkedTrackColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier
                                .padding(start = 4.dp)
                                .scale(0.82f)
                        )
                    }
                }
            }
        }
    }
}

private fun scheduleLabel(item: RecurringTransactionEntity): String = when (item.frequency) {
    RecurringFrequency.MONTHLY -> "Dia ${item.dueDay}"
    RecurringFrequency.WEEKLY -> "Toda semana: ${WeekDays[item.dueDay] ?: "?"}"
    RecurringFrequency.ANNUAL -> "Anual: ${item.dueDay}/${Months.getOrElse((item.dueMonth ?: 1) - 1) { "?" }}"
}
