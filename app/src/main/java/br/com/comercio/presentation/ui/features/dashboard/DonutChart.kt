package br.com.comercio.presentation.ui.features.dashboard

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import br.com.comercio.presentation.theme.comercioColors
import br.com.comercio.presentation.ui.common.formatCurrency
import java.math.BigDecimal

@Composable
fun DonutChart(
    net: BigDecimal,
    slices: List<Pair<Color, Float>>,
    modifier: Modifier = Modifier
) {
    var shouldAnimate by remember { mutableStateOf(false) }
    val validSlices = remember(slices) { slices.filter { it.second > 0f } }
    val totalFraction = remember(validSlices) {
        validSlices.sumOf { it.second.toDouble() }.toFloat()
    }
    val fillProgress by animateFloatAsState(
        targetValue = if (shouldAnimate) 1f else 0f,
        animationSpec = tween(
            durationMillis = 800,
            easing = FastOutSlowInEasing
        ),
        label = "donutFill"
    )

    LaunchedEffect(Unit) {
        shouldAnimate = true
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(216.dp)
            .padding(vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        val semanticColors = MaterialTheme.comercioColors
        val haloColor = MaterialTheme.colorScheme.surfaceVariant
        Box(
            modifier = Modifier.size(196.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val strokeWidth = size.minDimension * 0.11f
                val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
                if (validSlices.isEmpty()) {
                    drawArc(
                        color = haloColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                    )
                } else {
                    val gapDegrees = if (validSlices.size > 1) 4f else 0f
                    var sweepAccumulated = 0f
                    validSlices.forEachIndexed { index, slice ->
                        val fullSweep = if (index == validSlices.lastIndex) {
                            360f - sweepAccumulated
                        } else {
                            slice.second / totalFraction * 360f
                        }
                        val animatedSweep = (fullSweep - gapDegrees) * fillProgress
                        if (animatedSweep > 0f) {
                            drawArc(
                                color = slice.first,
                                startAngle = -90f + sweepAccumulated + (gapDegrees / 2f),
                                sweepAngle = animatedSweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                            )
                        }
                        sweepAccumulated += fullSweep
                    }
                }
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Saldo Atual",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = formatCurrency(net),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    color = if (net.signum() < 0) {
                        semanticColors.expenseText
                    } else {
                        semanticColors.incomeText
                    }
                )
            }
        }
    }
}
