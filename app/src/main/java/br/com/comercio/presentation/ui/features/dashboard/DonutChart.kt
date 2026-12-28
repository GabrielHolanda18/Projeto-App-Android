package br.com.comercio.presentation.ui.features.dashboard

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.comercio.presentation.theme.LocalPrivacyMode
import br.com.comercio.presentation.theme.comercioColors
import br.com.comercio.presentation.ui.common.formatCurrency
import java.math.BigDecimal
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin

internal const val SEGMENT_ARC_BLOCK_COUNT = 24

data class SegmentedArcItem(
    val label: String,
    val value: BigDecimal,
    val color: Color,
    val fraction: Float
)

@Composable
fun DonutChart(
    centerLabel: String,
    centerAmount: BigDecimal,
    centerAmountColor: Color,
    projectedNet: BigDecimal,
    items: List<SegmentedArcItem>,
    modifier: Modifier = Modifier
) {
    var shouldAnimate by remember { mutableStateOf(false) }
    val fillProgress by animateFloatAsState(
        targetValue = if (shouldAnimate) 1f else 0f,
        animationSpec = tween(
            durationMillis = 750,
            easing = FastOutSlowInEasing
        ),
        label = "segmentedArcFill"
    )

    LaunchedEffect(Unit) {
        shouldAnimate = true
    }

    val semanticColors = MaterialTheme.comercioColors
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val trackColor = if (isDark) {
        Color(0xFF23294E)
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }

    val blockColors = remember(items) {
        val counts = allocateArcBlocks(
            fractions = items.map { it.fraction },
            totalBlocks = SEGMENT_ARC_BLOCK_COUNT
        )
        buildList(SEGMENT_ARC_BLOCK_COUNT) {
            items.forEachIndexed { index, item ->
                repeat(counts.getOrElse(index) { 0 }) {
                    add(item.color)
                }
            }
        }
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, semanticColors.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val blockRadial = 22.dp.toPx()
                    val centerX = size.width / 2f
                    val centerY = size.height - 14.dp.toPx()
                    val maxRadiusByWidth = (size.width - blockRadial - 8.dp.toPx()) / 2f
                    val maxRadiusByHeight = centerY - blockRadial / 2f - 4.dp.toPx()
                    val radius = min(maxRadiusByWidth, maxRadiusByHeight).coerceAtLeast(1f)
                    val arcLength = PI.toFloat() * radius
                    val slotWidth = arcLength / SEGMENT_ARC_BLOCK_COUNT
                    val blockTangential = (slotWidth * 0.58f)
                        .coerceIn(5.dp.toPx(), 10.dp.toPx())
                    val corner = blockTangential * 0.45f
                    val stepDeg = 180f / SEGMENT_ARC_BLOCK_COUNT

                    for (index in 0 until SEGMENT_ARC_BLOCK_COUNT) {
                        val angleDeg = 180f + stepDeg * (index + 0.5f)
                        val angleRad = angleDeg * (PI / 180.0)
                        val px = centerX + radius * cos(angleRad).toFloat()
                        val py = centerY + radius * sin(angleRad).toFloat()
                        val topLeft = Offset(
                            x = px - blockRadial / 2f,
                            y = py - blockTangential / 2f
                        )
                        val blockSize = Size(width = blockRadial, height = blockTangential)
                        val cornerRadius = CornerRadius(corner, corner)

                        rotate(degrees = angleDeg, pivot = Offset(px, py)) {
                            drawRoundRect(
                                color = trackColor,
                                topLeft = topLeft,
                                size = blockSize,
                                cornerRadius = cornerRadius
                            )
                            val activeColor = blockColors.getOrNull(index)
                            if (activeColor != null) {
                                val blockAlpha = ((fillProgress * SEGMENT_ARC_BLOCK_COUNT) - index)
                                    .coerceIn(0f, 1f)
                                if (blockAlpha > 0f) {
                                    drawRoundRect(
                                        color = activeColor.copy(alpha = blockAlpha),
                                        topLeft = topLeft,
                                        size = blockSize,
                                        cornerRadius = cornerRadius
                                    )
                                }
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 28.dp, end = 28.dp, bottom = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = centerLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    val privacyMode = LocalPrivacyMode.current
                    Text(
                        text = formatCurrency(centerAmount, privacyMode),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 28.sp,
                            lineHeight = 34.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = centerAmountColor,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (items.isNotEmpty()) {
                SegmentedArcLegend(items = items)
            } else {
                Text(
                    text = "Sem movimentações neste período",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            HorizontalDivider(
                color = semanticColors.cardBorder.copy(alpha = 0.75f),
                thickness = 1.dp
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Saldo projetado do mês",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = formatCurrency(projectedNet, LocalPrivacyMode.current),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (projectedNet.signum() < 0) {
                        semanticColors.expenseText
                    } else {
                        semanticColors.incomeText
                    },
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun SegmentedArcLegend(items: List<SegmentedArcItem>) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                pair.forEach { item ->
                    LegendEntry(
                        item = item,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun LegendEntry(
    item: SegmentedArcItem,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color = item.color, shape = CircleShape)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = formatCurrency(item.value, LocalPrivacyMode.current),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

internal fun allocateArcBlocks(
    fractions: List<Float>,
    totalBlocks: Int = SEGMENT_ARC_BLOCK_COUNT
): List<Int> {
    if (fractions.isEmpty() || totalBlocks <= 0) return emptyList()
    val positiveIndices = fractions.indices.filter { fractions[it] > 0f }
    if (positiveIndices.isEmpty()) return List(fractions.size) { 0 }

    val result = IntArray(fractions.size)
    if (positiveIndices.size >= totalBlocks) {
        positiveIndices
            .sortedWith(compareByDescending<Int> { fractions[it] }.thenBy { it })
            .take(totalBlocks)
            .forEach { result[it] = 1 }
        return result.toList()
    }

    positiveIndices.forEach { result[it] = 1 }
    val remaining = totalBlocks - positiveIndices.size
    if (remaining == 0) return result.toList()

    val sumPositive = positiveIndices.sumOf { fractions[it].toDouble() }
    val remainders = mutableListOf<Pair<Int, Double>>()
    var allocatedExtra = 0

    positiveIndices.forEach { index ->
        val exact = remaining * (fractions[index].toDouble() / sumPositive)
        val whole = floor(exact).toInt()
        result[index] += whole
        allocatedExtra += whole
        remainders.add(index to (exact - whole))
    }

    val leftover = remaining - allocatedExtra
    remainders
        .sortedWith(
            compareByDescending<Pair<Int, Double>> { it.second }
                .thenByDescending { fractions[it.first] }
                .thenBy { it.first }
        )
        .take(leftover)
        .forEach { (index, _) ->
            result[index] += 1
        }

    return result.toList()
}
