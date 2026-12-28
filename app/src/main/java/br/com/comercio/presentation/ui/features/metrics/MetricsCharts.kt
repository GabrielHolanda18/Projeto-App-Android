package br.com.comercio.presentation.ui.features.metrics

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.comercio.presentation.theme.LocalPrivacyMode
import br.com.comercio.presentation.theme.comercioColors
import br.com.comercio.presentation.ui.common.categoryIconFor
import br.com.comercio.presentation.ui.common.formatCurrency
import java.math.BigDecimal
import java.util.Locale
import kotlinx.coroutines.flow.first

internal val ExpenseCategoryPalette = listOf(
    Color(0xFF6366F1), // Indigo
    Color(0xFF38BDF8), // Sky
    Color(0xFFF59E0B), // Amber
    Color(0xFFA78BFA), // Violet
    Color(0xFF2DD4BF), // Teal
    Color(0xFFFB7185), // Rose
    Color(0xFF94A3B8)  // Slate
)

internal val IncomeCategoryPalette = listOf(
    Color(0xFF22C55E), // Emerald
    Color(0xFF10B981), // Mint
    Color(0xFF2DD4BF), // Teal
    Color(0xFF38BDF8), // Sky
    Color(0xFF818CF8), // Indigo
    Color(0xFFA3E635)  // Lime
)

internal fun formatSignedCompactCurrency(value: BigDecimal): String {
    if (value.signum() < 0) {
        return "-${formatCompactCurrency(value.abs())}"
    }
    return formatCompactCurrency(value)
}

internal fun formatPercentageLabel(percentage: Float): String {
    val safe = percentage.takeIf { it.isFinite() } ?: 0f
    return if (safe % 1f == 0f || safe >= 10f) {
        String.format(Locale.ROOT, "%.0f%%", safe)
    } else {
        String.format(Locale.ROOT, "%.1f%%", safe).replace('.', ',')
    }
}

internal fun formatDisplayMoney(value: BigDecimal, privacyMode: Boolean): String =
    if (privacyMode) "R$ ••••" else formatCurrency(value)

@Composable
internal fun CashFlowSankeySection(
    totalIncome: BigDecimal,
    totalExpense: BigDecimal,
    segments: List<CashFlowSegment>,
    modifier: Modifier = Modifier
) {
    val semanticColors = MaterialTheme.comercioColors
    val privacyMode = LocalPrivacyMode.current
    val isDeficit = totalExpense > totalIncome
    val hasIncome = totalIncome.signum() > 0

    var animationStarted by remember(segments, totalIncome, totalExpense) { mutableStateOf(false) }
    val animationProgress by animateFloatAsState(
        targetValue = if (animationStarted) 1f else 0f,
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "sankeyFlowReveal"
    )
    LaunchedEffect(segments, totalIncome, totalExpense) {
        animationStarted = true
    }

    val segmentColors = remember(segments, semanticColors.income) {
        var expenseIndex = 0
        segments.map { segment ->
            if (segment.isRemainingBalance) {
                semanticColors.income
            } else {
                val color = ExpenseCategoryPalette[expenseIndex % ExpenseCategoryPalette.size]
                expenseIndex++
                color
            }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = if (hasIncome) "Entradas" else "Saídas",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = formatDisplayMoney(
                        if (hasIncome) totalIncome else totalExpense,
                        privacyMode
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (hasIncome) semanticColors.incomeText else semanticColors.expenseText
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (isDeficit) "Destino (acima da entrada)" else "Destino das entradas",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${segments.size} ${if (segments.size == 1) "bloco" else "blocos"}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        val sankeySummary = remember(segments, totalIncome, totalExpense, privacyMode) {
            if (privacyMode) {
                "Fluxo de caixa com ${segments.size} segmentos"
            } else {
                "Fluxo de caixa: entradas de ${formatCurrency(totalIncome)} distribuídas em ${segments.size} segmentos"
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
                .clearAndSetSemantics { contentDescription = sankeySummary }
        ) {
            if (segments.isEmpty() || size.width <= 0f || size.height <= 0f) return@Canvas

            val barWidth = 14.dp.toPx()
            val barRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            val chartHeight = size.height
            val leftBarX = 0f
            val rightBarX = size.width - barWidth
            val ribbonStartX = leftBarX + barWidth + 2.dp.toPx()
            val ribbonEndX = rightBarX - 2.dp.toPx()

            val weights = segments.map { it.amount.toFloat().coerceAtLeast(0f) }
            val totalWeight = weights.sum().takeIf { it > 0f } ?: return@Canvas

            val gapPx = if (segments.size > 1) 6.dp.toPx() else 0f
            val totalGap = gapPx * (segments.size - 1)
            val usableRightHeight = (chartHeight - totalGap).coerceAtLeast(1f)
            val minSegHeight = minOf(12.dp.toPx(), usableRightHeight / segments.size)

            val rawHeights = weights.map { usableRightHeight * (it / totalWeight) }
            val clampedHeights = rawHeights.map { it.coerceAtLeast(minSegHeight) }
            val clampedSum = clampedHeights.sum().coerceAtLeast(1f)
            val scaleFactor = usableRightHeight / clampedSum
            val rightHeights = clampedHeights.map { it * scaleFactor }

            val incomeFloat = totalIncome.toFloat().coerceAtLeast(0f)
            val expenseFloat = totalExpense.toFloat().coerceAtLeast(0f)
            val sourceTotal = maxOf(incomeFloat, expenseFloat).coerceAtLeast(1f)
            val incomeRatio = (incomeFloat / sourceTotal).coerceIn(0f, 1f)
            val incomeBarHeight = chartHeight * incomeRatio
            val deficitBarHeight = chartHeight - incomeBarHeight

            val sourceIncomeColor = semanticColors.income
            val sourceDeficitColor = semanticColors.expense

            // Draw ribbons first so bars stay crisp on top
            val revealRightX = ribbonStartX + (ribbonEndX - ribbonStartX) * animationProgress
            clipRect(left = 0f, top = 0f, right = revealRightX.coerceAtLeast(ribbonStartX), bottom = chartHeight) {
                var leftCursor = 0f
                var rightCursor = 0f
                segments.forEachIndexed { index, _ ->
                    val leftSliceHeight = chartHeight * (weights[index] / totalWeight)
                    val leftTop = leftCursor
                    val leftBottom = (leftCursor + leftSliceHeight).coerceAtMost(chartHeight)
                    val rightTop = rightCursor
                    val rightBottom = (rightCursor + rightHeights[index]).coerceAtMost(chartHeight)

                    val targetColor = segmentColors[index]
                    val startColor = if (leftTop < incomeBarHeight && hasIncome) {
                        sourceIncomeColor
                    } else {
                        sourceDeficitColor
                    }

                    val cp1X = ribbonStartX + (ribbonEndX - ribbonStartX) * 0.45f
                    val cp2X = ribbonStartX + (ribbonEndX - ribbonStartX) * 0.55f

                    val ribbonPath = Path().apply {
                        moveTo(ribbonStartX, leftTop)
                        cubicTo(cp1X, leftTop, cp2X, rightTop, ribbonEndX, rightTop)
                        lineTo(ribbonEndX, rightBottom)
                        cubicTo(cp2X, rightBottom, cp1X, leftBottom, ribbonStartX, leftBottom)
                        close()
                    }
                    drawPath(
                        path = ribbonPath,
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                startColor.copy(alpha = 0.28f),
                                targetColor.copy(alpha = 0.48f)
                            ),
                            startX = ribbonStartX,
                            endX = ribbonEndX
                        )
                    )

                    val edgePath = Path().apply {
                        moveTo(ribbonStartX, leftTop + 0.5f)
                        cubicTo(
                            cp1X, leftTop + 0.5f,
                            cp2X, rightTop + 0.5f,
                            ribbonEndX, rightTop + 0.5f
                        )
                    }
                    drawPath(
                        path = edgePath,
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                startColor.copy(alpha = 0.55f),
                                targetColor.copy(alpha = 0.80f)
                            ),
                            startX = ribbonStartX,
                            endX = ribbonEndX
                        ),
                        style = Stroke(width = 1.dp.toPx())
                    )

                    leftCursor = leftBottom
                    rightCursor = rightBottom + gapPx
                }
            }

            // Left source bar(s)
            if (incomeBarHeight > 0f) {
                val topHeight = if (deficitBarHeight > 2.dp.toPx()) {
                    (incomeBarHeight - 2.dp.toPx()).coerceAtLeast(4.dp.toPx())
                } else {
                    incomeBarHeight
                }
                drawRoundRect(
                    color = sourceIncomeColor,
                    topLeft = Offset(leftBarX, 0f),
                    size = Size(barWidth, topHeight),
                    cornerRadius = barRadius
                )
            }
            if (deficitBarHeight > 0.5f) {
                val deficitTop = if (incomeBarHeight > 0f) incomeBarHeight + 2.dp.toPx() else 0f
                val deficitHeight = (chartHeight - deficitTop).coerceAtLeast(4.dp.toPx())
                drawRoundRect(
                    color = sourceDeficitColor.copy(alpha = 0.85f),
                    topLeft = Offset(leftBarX, deficitTop.coerceAtMost(chartHeight - deficitHeight)),
                    size = Size(barWidth, deficitHeight),
                    cornerRadius = barRadius
                )
            }

            // Right destination stacked bars
            var rightCursor = 0f
            segments.forEachIndexed { index, _ ->
                val segHeight = rightHeights[index]
                drawRoundRect(
                    color = segmentColors[index],
                    topLeft = Offset(rightBarX, rightCursor),
                    size = Size(barWidth, segHeight),
                    cornerRadius = barRadius
                )
                rightCursor += segHeight + gapPx
            }
        }

        // Clean proportional legend below Canvas
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            segments.forEachIndexed { index, segment ->
                val color = segmentColors[index]
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(color)
                    )
                    Text(
                        text = segment.label,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (segment.isRemainingBalance) {
                            FontWeight.SemiBold
                        } else {
                            FontWeight.Medium
                        },
                        color = if (segment.isRemainingBalance) {
                            semanticColors.incomeText
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = formatDisplayMoney(segment.amount, privacyMode),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = color.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = formatPercentageLabel(segment.percentage),
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = color
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun MonthlyBalanceAreaChart(
    data: List<MonthlyCashFlowData>,
    modifier: Modifier = Modifier
) {
    if (data.isEmpty()) return

    val semanticColors = MaterialTheme.comercioColors
    val privacyMode = LocalPrivacyMode.current
    val textMeasurer = rememberTextMeasurer()

    val values = remember(data) {
        data.map { item ->
            item.netBalance.toFloat().takeIf { it.isFinite() } ?: 0f
        }
    }
    val latestValue = values.lastOrNull() ?: 0f
    val lineColor = when {
        latestValue > 0f -> semanticColors.income
        latestValue < 0f -> semanticColors.expense
        else -> semanticColors.accentIndigo
    }
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val labelMutedColor = MaterialTheme.colorScheme.onSurfaceVariant
    val surfaceColor = MaterialTheme.colorScheme.surface

    var animationStarted by remember(data) { mutableStateOf(false) }
    val animationProgress by animateFloatAsState(
        targetValue = if (animationStarted) 1f else 0f,
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "balanceAreaReveal"
    )
    LaunchedEffect(data) {
        animationStarted = true
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val chartWidth = maxOf(maxWidth, 56.dp * data.size)
        val horizontalScrollState = rememberScrollState()
        if (chartWidth > maxWidth) {
            LaunchedEffect(chartWidth, maxWidth) {
                snapshotFlow { horizontalScrollState.maxValue }
                    .first { it > 0 }
                horizontalScrollState.scrollTo(horizontalScrollState.maxValue)
            }
        }

        val accessibilityDesc = remember(data, privacyMode) {
            if (privacyMode) {
                "Evolução do saldo mensal nos últimos ${data.size} meses"
            } else {
                data.joinToString("; ") { "${it.month}: ${formatSignedCompactCurrency(it.netBalance)}" }
            }
        }
        val pointLabelLayouts = remember(
            data,
            privacyMode,
            semanticColors.income,
            semanticColors.expense,
            semanticColors.accentIndigo,
            labelMutedColor,
            textMeasurer
        ) {
            data.map { item ->
                val pointColor = when {
                    item.netBalance.signum() > 0 -> semanticColors.income
                    item.netBalance.signum() < 0 -> semanticColors.expense
                    else -> semanticColors.accentIndigo
                }
                val labelText = if (privacyMode) {
                    "•••"
                } else {
                    formatSignedCompactCurrency(item.netBalance)
                }
                val labelColor = if (item.isCurrentMonth) pointColor else labelMutedColor
                val layout = textMeasurer.measure(
                    text = AnnotatedString(labelText),
                    style = TextStyle(
                        color = labelColor,
                        fontSize = 9.sp,
                        fontWeight = if (item.isCurrentMonth) {
                            FontWeight.Bold
                        } else {
                            FontWeight.Medium
                        },
                        lineHeight = 11.sp
                    ),
                    maxLines = 1
                )
                Triple(layout, pointColor, labelColor)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(horizontalScrollState)
        ) {
            Column(
                modifier = Modifier
                    .width(chartWidth)
                    .clearAndSetSemantics { contentDescription = accessibilityDesc }
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(196.dp)
                ) {
                    if (size.width <= 0f || size.height <= 0f) return@Canvas

                    val topPadding = 26.dp.toPx()
                    val bottomPadding = 22.dp.toPx()
                    val plotHeight = (size.height - topPadding - bottomPadding).coerceAtLeast(1f)

                    val rawMax = values.maxOrNull() ?: 0f
                    val rawMin = values.minOrNull() ?: 0f
                    val hasNonZero = rawMax != 0f || rawMin != 0f

                    val maxBound: Float
                    val minBound: Float
                    if (!hasNonZero) {
                        maxBound = 1f
                        minBound = -1f
                    } else {
                        val upper = maxOf(rawMax, 0f)
                        val lower = minOf(rawMin, 0f)
                        val span = (upper - lower).coerceAtLeast(1f)
                        maxBound = upper + span * 0.12f
                        minBound = lower - span * 0.12f
                    }
                    val totalSpan = (maxBound - minBound).coerceAtLeast(1f)

                    fun yFor(value: Float): Float =
                        topPadding + plotHeight * (1f - (value - minBound) / totalSpan)

                    val zeroY = yFor(0f).coerceIn(topPadding, topPadding + plotHeight)
                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)

                    // Subtle horizontal gridlines
                    val gridFractions = listOf(0f, 0.5f, 1f)
                    gridFractions.forEach { frac ->
                        val y = topPadding + plotHeight * frac
                        drawLine(
                            color = gridColor.copy(alpha = 0.28f),
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = dashEffect
                        )
                    }

                    // Highlighted zero baseline
                    drawLine(
                        color = gridColor.copy(alpha = 0.75f),
                        start = Offset(0f, zeroY),
                        end = Offset(size.width, zeroY),
                        strokeWidth = 1.2.dp.toPx()
                    )

                    val colWidth = size.width / data.size
                    val points = data.indices.map { i ->
                        Offset(
                            x = colWidth * i + colWidth / 2f,
                            y = yFor(values[i])
                        )
                    }

                    val linePath = Path().apply {
                        moveTo(points.first().x, points.first().y)
                        for (i in 0 until points.lastIndex) {
                            val current = points[i]
                            val next = points[i + 1]
                            val midX = (current.x + next.x) / 2f
                            cubicTo(midX, current.y, midX, next.y, next.x, next.y)
                        }
                    }

                    val areaPath = Path().apply {
                        moveTo(points.first().x, zeroY)
                        lineTo(points.first().x, points.first().y)
                        for (i in 0 until points.lastIndex) {
                            val current = points[i]
                            val next = points[i + 1]
                            val midX = (current.x + next.x) / 2f
                            cubicTo(midX, current.y, midX, next.y, next.x, next.y)
                        }
                        lineTo(points.last().x, zeroY)
                        close()
                    }

                    val revealWidth = size.width * animationProgress
                    clipRect(left = 0f, top = 0f, right = revealWidth, bottom = size.height) {
                        // Translucent vertical gradient fill
                        drawPath(
                            path = areaPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    lineColor.copy(alpha = 0.34f),
                                    lineColor.copy(alpha = 0.03f)
                                ),
                                startY = topPadding,
                                endY = topPadding + plotHeight
                            )
                        )

                        // Smooth stroke
                        drawPath(
                            path = linePath,
                            color = lineColor,
                            style = Stroke(
                                width = 2.75.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    }

                    // Data points & labels
                    points.forEachIndexed { index, pt ->
                        val item = data[index]
                        val (textLayout, pointColor, labelColor) = pointLabelLayouts[index]
                        if (pt.x <= revealWidth + colWidth * 0.15f) {
                            if (item.isCurrentMonth) {
                                drawCircle(
                                    color = pointColor.copy(alpha = 0.22f),
                                    radius = 9.dp.toPx(),
                                    center = pt
                                )
                            }
                            drawCircle(
                                color = surfaceColor,
                                radius = if (item.isCurrentMonth) 5.5.dp.toPx() else 4.dp.toPx(),
                                center = pt
                            )
                            drawCircle(
                                color = pointColor,
                                radius = if (item.isCurrentMonth) 3.8.dp.toPx() else 2.8.dp.toPx(),
                                center = pt
                            )

                            val placeBelow = values[index] < 0f && pt.y + 10.dp.toPx() + textLayout.size.height < size.height
                            val textY = if (placeBelow) {
                                pt.y + 8.dp.toPx()
                            } else {
                                (pt.y - textLayout.size.height - 8.dp.toPx()).coerceAtLeast(0f)
                            }
                            val textX = (pt.x - textLayout.size.width / 2f)
                                .coerceIn(0f, (size.width - textLayout.size.width).coerceAtLeast(0f))

                            drawText(
                                textLayoutResult = textLayout,
                                color = labelColor.copy(alpha = animationProgress.coerceIn(0f, 1f)),
                                topLeft = Offset(textX, textY)
                            )
                        }
                    }
                }

                // Month labels aligned with columns
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                ) {
                    data.forEach { item ->
                        Text(
                            text = item.month,
                            modifier = Modifier.weight(1f),
                            color = if (item.isCurrentMonth) {
                                lineColor
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (item.isCurrentMonth) {
                                FontWeight.Bold
                            } else {
                                FontWeight.Medium
                            },
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun CategoryRankingCard(
    title: String,
    subtitle: String,
    categories: List<CategoryBreakdownItem>,
    palette: List<Color>,
    emptyMessage: String,
    modifier: Modifier = Modifier
) {
    val semanticColors = MaterialTheme.comercioColors
    val privacyMode = LocalPrivacyMode.current

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, semanticColors.cardBorder),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (categories.isEmpty()) {
                Text(
                    text = emptyMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                var animationStarted by remember(categories) { mutableStateOf(false) }
                val barProgress by animateFloatAsState(
                    targetValue = if (animationStarted) 1f else 0f,
                    animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
                    label = "categoryBarProgress"
                )
                LaunchedEffect(categories) {
                    animationStarted = true
                }

                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    categories.forEachIndexed { index, item ->
                        val accentColor = palette[index % palette.size]
                        val fraction = ((item.percentage / 100f) * barProgress).coerceIn(0f, 1f)
                        val countLabel = if (item.transactionCount == 1) {
                            "1 lançamento"
                        } else {
                            "${item.transactionCount} lançamentos"
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(accentColor.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = categoryIconFor(item.category),
                                        contentDescription = null,
                                        tint = accentColor,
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
                                        text = countLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = formatDisplayMoney(item.total, privacyMode),
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = formatPercentageLabel(item.percentage),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = accentColor
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(semanticColors.subtleSurface)
                            ) {
                                if (fraction > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(fraction.coerceAtLeast(0.02f))
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(accentColor)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
