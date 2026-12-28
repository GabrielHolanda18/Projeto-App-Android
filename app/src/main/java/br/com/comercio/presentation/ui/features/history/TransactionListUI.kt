package br.com.comercio.presentation.ui.features.history

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.com.comercio.data.model.TransactionType
import br.com.comercio.domain.model.TransactionListItem
import br.com.comercio.presentation.theme.LocalPrivacyMode
import br.com.comercio.presentation.theme.comercioColors
import br.com.comercio.presentation.ui.common.IconActionButton
import br.com.comercio.presentation.ui.common.categoryIconFor
import br.com.comercio.presentation.ui.common.formatCurrency
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val HistoryCardShape = RoundedCornerShape(16.dp)

private enum class HistoryCardSwipeValue {
    Closed,
    ActionsRevealed
}

@Composable
fun TransactionListUI(
    groups: Map<String, List<TransactionListItem>>,
    canLoadMore: Boolean,
    onLoadMore: () -> Unit,
    onEdit: (String) -> Unit,
    onDelete: (TransactionListItem) -> Unit,
    onConfirmProjection: (TransactionListItem) -> Unit
) {
    var hasShownSwipeHint by rememberSaveable { mutableStateOf(false) }
    val swipeHintTargetId = groups.values.firstNotNullOfOrNull { rows ->
        rows.firstOrNull()?.transaction?.id
    }

    LazyColumn {
        groups.forEach { (dateLabel, items) ->
            stickyHeader(key = "group-$dateLabel") {
                Surface(color = MaterialTheme.colorScheme.background) {
                    Text(
                        text = dateLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 6.dp)
                    )
                }
            }
            items(items, key = { it.transaction.id }) { item ->
                TransactionItemRow(
                    item = item,
                    shouldShowSwipeHint = !hasShownSwipeHint &&
                        item.transaction.id == swipeHintTargetId,
                    onSwipeHintShown = { hasShownSwipeHint = true },
                    onEdit = { onEdit(item.transaction.id) },
                    onDelete = { onDelete(item) },
                    onConfirmProjection = { onConfirmProjection(item) }
                )
            }
        }
        if (canLoadMore) {
            item(key = "load-more-${groups.values.sumOf { it.size }}") {
                LaunchedEffect(Unit) { onLoadMore() }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                }
            }
        }
    }
}

@Composable
private fun TransactionItemRow(
    item: TransactionListItem,
    shouldShowSwipeHint: Boolean,
    onSwipeHintShown: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onConfirmProjection: () -> Unit
) {
    val transaction = item.transaction
    val isIncome = transaction.type == TransactionType.INCOME
    val isProjected = item.isProjected
    val semanticColors = MaterialTheme.comercioColors
    val accent = if (isIncome) semanticColors.income else semanticColors.expense
    val valueColor = if (isIncome) semanticColors.incomeText else semanticColors.expenseText
    val icon = categoryIconFor(transaction.category)
    val actionWidth = 104.dp
    val actionWidthPx = with(LocalDensity.current) { actionWidth.toPx() }
    val swipeState = remember(item.transaction.id) {
        AnchoredDraggableState(HistoryCardSwipeValue.Closed)
    }
    val scope = rememberCoroutineScope()
    var animateSwipeHint by remember { mutableStateOf(false) }
    val hintOffset = animateFloatAsState(
        targetValue = if (animateSwipeHint) -40f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "historySwipeHint"
    )
    val actionBackground = MaterialTheme.colorScheme.surfaceVariant
    LaunchedEffect(actionWidthPx, shouldShowSwipeHint) {
        swipeState.updateAnchors(
            DraggableAnchors {
                HistoryCardSwipeValue.Closed at 0f
                HistoryCardSwipeValue.ActionsRevealed at -actionWidthPx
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
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(HistoryCardShape)
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(actionBackground)
                .padding(end = 12.dp),
            contentAlignment = Alignment.CenterEnd
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isProjected) {
                    IconActionButton(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Confirmar previsão",
                        onClick = {
                            onConfirmProjection()
                            scope.launch { swipeState.snapTo(HistoryCardSwipeValue.Closed) }
                        },
                        tint = MaterialTheme.colorScheme.onSurface,
                        containerColor = MaterialTheme.colorScheme.surface,
                        visualSize = 36.dp,
                        iconSize = 18.dp,
                        touchTargetSize = 40.dp,
                        showBorder = true
                    )
                } else {
                    IconActionButton(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Editar lançamento",
                        onClick = {
                            onEdit()
                            scope.launch { swipeState.snapTo(HistoryCardSwipeValue.Closed) }
                        },
                        tint = MaterialTheme.colorScheme.onSurface,
                        containerColor = MaterialTheme.colorScheme.surface,
                        visualSize = 36.dp,
                        iconSize = 18.dp,
                        touchTargetSize = 40.dp,
                        showBorder = true
                    )
                }

                IconActionButton(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = if (isProjected) {
                        "Excluir previsão deste mês"
                    } else {
                        "Excluir lançamento"
                    },
                    onClick = {
                        onDelete()
                        scope.launch { swipeState.snapTo(HistoryCardSwipeValue.Closed) }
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

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .offset {
                    val dragOffset = swipeState.offset.takeIf { !it.isNaN() } ?: 0f
                    val currentHintOffset =
                        if (swipeState.currentValue == HistoryCardSwipeValue.Closed) {
                            hintOffset.value
                        } else {
                            0f
                        }
                    androidx.compose.ui.unit.IntOffset(
                        (dragOffset + currentHintOffset).roundToInt(),
                        0
                    )
                }
                .anchoredDraggable(swipeState, orientation = Orientation.Horizontal),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, semanticColors.cardBorder),
            shape = HistoryCardShape
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        enabled = !isProjected ||
                            swipeState.currentValue == HistoryCardSwipeValue.ActionsRevealed
                    ) {
                        if (swipeState.currentValue == HistoryCardSwipeValue.ActionsRevealed) {
                            scope.launch { swipeState.snapTo(HistoryCardSwipeValue.Closed) }
                        } else if (!isProjected) {
                            onEdit()
                        }
                    }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(modifier = Modifier.size(44.dp)) {
                    Surface(
                        color = accent.copy(alpha = 0.14f),
                        contentColor = accent,
                        shape = CircleShape,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(11.dp)
                            .clip(CircleShape)
                            .background(accent)
                            .border(
                                width = 1.5.dp,
                                color = MaterialTheme.colorScheme.surface,
                                shape = CircleShape
                            )
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = transaction.category,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = transaction.description.ifBlank { "Sem descrição" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "${if (isIncome) "+" else "−"} ${formatCurrency(transaction.amount, LocalPrivacyMode.current)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = valueColor,
                        maxLines = 1
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isProjected) {
                            Surface(
                                shape = CircleShape,
                                color = semanticColors.accentIndigo.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "Previsto",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semanticColors.accentIndigo,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = formatTime(transaction.timestamp),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

private fun formatTime(timestamp: Long): String =
    SimpleDateFormat("HH:mm", Locale.forLanguageTag("pt-BR")).format(Date(timestamp))

internal fun friendlyDate(timestamp: Long): String {
    val date = java.util.Calendar.getInstance().apply { timeInMillis = timestamp }
    val today = java.util.Calendar.getInstance()
    val yesterday = java.util.Calendar.getInstance().apply { add(java.util.Calendar.DAY_OF_YEAR, -1) }
    return when {
        dayKey(date) == dayKey(today) -> "Hoje"
        dayKey(date) == dayKey(yesterday) -> "Ontem"
        else -> SimpleDateFormat("dd/MM", Locale.forLanguageTag("pt-BR")).format(date.time)
    }
}

private fun dayKey(calendar: java.util.Calendar): String =
    "${calendar.get(java.util.Calendar.YEAR)}-${calendar.get(java.util.Calendar.DAY_OF_YEAR)}"
