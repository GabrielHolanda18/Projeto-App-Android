package br.com.comercio.presentation.ui.features.metrics

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import br.com.comercio.R
import br.com.comercio.presentation.theme.LocalPrivacyMode
import br.com.comercio.presentation.theme.comercioColors
import java.math.BigDecimal
import java.math.RoundingMode
import kotlinx.coroutines.flow.first

@Immutable
data class MonthlyBarData(
    val month: String,
    val totalValue: Float,
    val valueLabel: String,
    val isHighlighted: Boolean = false
)

@Composable
fun MonthlyBarChart(
    data: List<MonthlyBarData>,
    modifier: Modifier = Modifier,
    highlightedColor: Color = MaterialTheme.comercioColors.expense,
    neutralColor: Color = MaterialTheme.colorScheme.outlineVariant,
    placeholderColor: Color = Color.LightGray.copy(alpha = 0.08f),
    barContentDescription: ((MonthlyBarData) -> String)? = null
) {
    val privacyMode = LocalPrivacyMode.current
    val safeValues = remember(data) {
        data.map { item ->
            item.totalValue.takeIf { it.isFinite() }?.coerceAtLeast(0f) ?: 0f
        }
    }
    val maxValue = remember(safeValues) { safeValues.maxOrNull() ?: 0f }
    val textMeasurer = rememberTextMeasurer()
    var animationStarted by remember(data) { mutableStateOf(false) }
    val animationProgress by animateFloatAsState(
        targetValue = if (animationStarted) 1f else 0f,
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "monthlyBarsGrowth"
    )

    LaunchedEffect(data) {
        animationStarted = true
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val chartWidth = maxOf(maxWidth, 52.dp * data.size)
        val horizontalScrollState = rememberScrollState()
        if (chartWidth > maxWidth) {
            LaunchedEffect(chartWidth, maxWidth) {
                snapshotFlow { horizontalScrollState.maxValue }
                    .first { it > 0 }
                horizontalScrollState.scrollTo(horizontalScrollState.maxValue)
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(horizontalScrollState)
        ) {
            Row(
                modifier = Modifier.width(chartWidth),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Bottom
            ) {
                data.forEachIndexed { index, item ->
                    val value = safeValues[index]
                    val barColor = if (item.isHighlighted) {
                        highlightedColor
                    } else {
                        highlightedColor.copy(alpha = 0.35f)
                    }
                    val valueLabelColor = if (item.isHighlighted) {
                        highlightedColor
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    val valueTextStyle = TextStyle(
                        color = valueLabelColor,
                        fontSize = 9.sp,
                        fontWeight = if (item.isHighlighted) {
                            FontWeight.Bold
                        } else {
                            FontWeight.Medium
                        },
                        lineHeight = 11.sp
                    )
                    val displayedValueLabel = if (privacyMode) "•••" else item.valueLabel
                    val valueTextLayout = remember(displayedValueLabel, valueTextStyle, textMeasurer) {
                        textMeasurer.measure(
                            text = AnnotatedString(displayedValueLabel),
                            style = valueTextStyle,
                            maxLines = 1
                        )
                    }
                    val barDescription = barContentDescription?.invoke(
                        if (privacyMode) item.copy(valueLabel = "valor oculto") else item
                    ) ?: stringResource(
                        R.string.metrics_bar_description,
                        item.month,
                        if (privacyMode) "valor oculto" else item.valueLabel
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clearAndSetSemantics {
                                contentDescription = barDescription
                            },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(216.dp)
                        ) {
                            val barWidth = 32.dp.toPx().coerceAtMost(size.width * 0.8f)
                            val left = (size.width - barWidth) / 2f
                            val labelGap = 8.dp.toPx()
                            val labelHeight = valueTextLayout.size.height.toFloat()
                            val availableBarHeight = (size.height - labelHeight - labelGap)
                                .coerceAtLeast(0f)
                            val proportionalHeight = if (maxValue > 0f) {
                                availableBarHeight * (value / maxValue) * animationProgress
                            } else {
                                0f
                            }
                            val barHeight = if (proportionalHeight > 0f) {
                                proportionalHeight
                                    .coerceAtLeast(2.dp.toPx())
                                    .coerceAtMost(availableBarHeight)
                            } else {
                                0f
                            }
                            val top = size.height - barHeight
                            val baselineWidth = 1.dp.toPx()
                            val baselineY = size.height - baselineWidth / 2f
                            val right = left + barWidth

                            if (left > 0f) {
                                drawLine(
                                    color = neutralColor.copy(alpha = 0.55f),
                                    start = Offset(0f, baselineY),
                                    end = Offset(left, baselineY),
                                    strokeWidth = baselineWidth
                                )
                            }
                            if (right < size.width) {
                                drawLine(
                                    color = neutralColor.copy(alpha = 0.55f),
                                    start = Offset(right, baselineY),
                                    end = Offset(size.width, baselineY),
                                    strokeWidth = baselineWidth
                                )
                            }

                            if (value == 0f) {
                                val placeholderHeight = 10.dp.toPx()
                                val placeholderRadius = placeholderHeight / 2f
                                drawRoundRect(
                                    color = placeholderColor,
                                    topLeft = Offset(left, size.height - placeholderHeight),
                                    size = Size(barWidth, placeholderHeight),
                                    cornerRadius = CornerRadius(
                                        placeholderRadius,
                                        placeholderRadius
                                    )
                                )
                            } else if (barHeight > 0f) {
                                val radius = minOf(8.dp.toPx(), barWidth / 2f, barHeight / 2f)
                                drawTopRoundedBar(
                                    color = barColor,
                                    left = left,
                                    top = top,
                                    width = barWidth,
                                    height = barHeight,
                                    radius = radius
                                )
                                drawText(
                                    textLayoutResult = valueTextLayout,
                                    color = valueLabelColor.copy(
                                        alpha = animationProgress.coerceIn(0f, 1f)
                                    ),
                                    topLeft = Offset(
                                        x = (size.width - valueTextLayout.size.width) / 2f,
                                        y = (top - labelHeight - labelGap).coerceAtLeast(0f)
                                    )
                                )
                            }
                        }
                        Text(
                            text = item.month,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            color = if (item.isHighlighted) {
                                highlightedColor
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (item.isHighlighted) {
                                FontWeight.Bold
                            } else {
                                FontWeight.Medium
                            },
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawTopRoundedBar(
    color: Color,
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    radius: Float
) {
    val right = left + width
    val bottom = top + height
    val path = Path().apply {
        moveTo(left, bottom)
        lineTo(left, top + radius)
        quadraticTo(left, top, left + radius, top)
        lineTo(right - radius, top)
        quadraticTo(right, top, right, top + radius)
        lineTo(right, bottom)
        close()
    }
    drawPath(path = path, color = color)
}

internal fun formatCompactCurrency(value: BigDecimal): String {
    val nonNegative = value.max(BigDecimal.ZERO)
    return when {
        nonNegative >= BigDecimal("1000000") ->
            "R$${formatCompactNumber(nonNegative.divide(BigDecimal("1000000")))}mi"

        nonNegative >= BigDecimal("1000") ->
            "R$${formatCompactNumber(nonNegative.divide(BigDecimal("1000")))}k"

        else -> "R$${nonNegative.setScale(0, RoundingMode.HALF_UP).toPlainString()}"
    }
}

private fun formatCompactNumber(value: BigDecimal): String =
    value.setScale(1, RoundingMode.HALF_UP)
        .stripTrailingZeros()
        .toPlainString()
        .replace('.', ',')
