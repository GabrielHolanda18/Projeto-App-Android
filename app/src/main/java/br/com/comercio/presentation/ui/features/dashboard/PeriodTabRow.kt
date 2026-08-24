package br.com.comercio.presentation.ui.features.dashboard

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import br.com.comercio.presentation.ui.common.MonthPeriod

@Composable
fun PeriodTabRow(
    periods: List<MonthPeriod>,
    selectedIndex: Int,
    onPeriodSelected: (MonthPeriod) -> Unit
) {
    ScrollableTabRow(
        selectedTabIndex = selectedIndex,
        containerColor = Color.Transparent,
        edgePadding = 8.dp,
        indicator = {},
        divider = {}
    ) {
        periods.forEachIndexed { index, period ->
            Tab(
                selected = index == selectedIndex,
                onClick = { onPeriodSelected(period) },
                modifier = Modifier.padding(horizontal = 4.dp)
            ) {
                PillTab(
                    isSelected = index == selectedIndex,
                    label = period.label()
                )
            }
        }
    }
}

@Composable
private fun PillTab(isSelected: Boolean, label: String) {
    val background by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = tween(200),
        label = "pillBackground"
    )
    val content by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(200),
        label = "pillContent"
    )

    Surface(
        color = background,
        contentColor = content,
        shape = RoundedCornerShape(50),
        border = BorderStroke(
            width = 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
        ),
        modifier = Modifier
            .height(36.dp)
            .padding(vertical = 6.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 16.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = content
            )
        }
    }
}

private fun MonthPeriod.label(): String = when (this) {
    MonthPeriod.GERAL -> "Tudo"
    else -> name.lowercase().replaceFirstChar { it.uppercaseChar() }
}
