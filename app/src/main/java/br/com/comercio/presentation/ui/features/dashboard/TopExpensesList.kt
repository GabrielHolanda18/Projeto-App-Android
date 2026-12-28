package br.com.comercio.presentation.ui.features.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.com.comercio.data.local.database.dao.CategoryTotal
import br.com.comercio.presentation.theme.LocalPrivacyMode
import br.com.comercio.presentation.theme.comercioColors
import br.com.comercio.presentation.ui.common.categoryIconFor
import br.com.comercio.presentation.ui.common.formatCurrency

@Composable
fun TopExpensesList(
    categories: List<Pair<CategoryTotal, Color>>,
    modifier: Modifier = Modifier
) {
    if (categories.isEmpty()) return
    val semanticColors = MaterialTheme.comercioColors
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, semanticColors.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Maiores gastos",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            categories.forEachIndexed { index, (category, color) ->
                if (index > 0) {
                    HorizontalDivider(
                        color = semanticColors.cardBorder,
                        thickness = 1.dp
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier.size(38.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = color.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, semanticColors.cardBorder)
                    ) {
                        Icon(
                            imageVector = categoryIconFor(category.categoryKey),
                            contentDescription = null,
                            tint = color,
                            modifier = Modifier.padding(9.dp)
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp)
                    ) {
                        Text(
                            text = category.categoryKey,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Total no período",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = formatCurrency(category.total, LocalPrivacyMode.current),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = semanticColors.expenseText,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
