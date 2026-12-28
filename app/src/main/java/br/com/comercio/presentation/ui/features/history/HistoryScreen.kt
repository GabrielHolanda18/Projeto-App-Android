package br.com.comercio.presentation.ui.features.history

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.com.comercio.domain.model.TransactionListItem
import br.com.comercio.presentation.theme.comercioColors
import br.com.comercio.presentation.ui.common.MonthPeriod
import br.com.comercio.presentation.ui.common.UiState
import br.com.comercio.presentation.ui.common.categoryIconFor
import br.com.comercio.presentation.ui.features.dashboard.PeriodTabRow

@Composable
fun HistoryScreen(
    uiState: UiState<Map<String, List<TransactionListItem>>>,
    selectedPeriod: MonthPeriod,
    searchQuery: String,
    selectedFilter: HistoryFilter,
    canLoadMore: Boolean,
    onPeriodSelected: (MonthPeriod) -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onFilterSelected: (HistoryFilter) -> Unit,
    onClearFilters: () -> Unit,
    onLoadMore: () -> Unit,
    onEditTransaction: (String) -> Unit,
    onDeleteTransaction: (TransactionListItem) -> Unit,
    onConfirmProjection: (TransactionListItem) -> Unit,
    selectedCategory: String? = null,
    availableCategories: List<String> = emptyList(),
    selectedDateRange: HistoryDateRange = HistoryDateRange.ALL,
    onCategorySelected: (String?) -> Unit = {},
    onDateRangeSelected: (HistoryDateRange) -> Unit = {}
) {
    val activeFilterCount = countActiveHistoryFilters(
        searchQuery = searchQuery,
        selectedFilter = selectedFilter,
        selectedCategory = selectedCategory,
        selectedDateRange = selectedDateRange
    )
    val hasActiveFilter = activeFilterCount > 0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        SearchBarUI(
            value = searchQuery,
            onValueChange = onSearchQueryChanged,
            hasActiveFilters = hasActiveFilter,
            activeFilterCount = activeFilterCount,
            onClearFilters = onClearFilters,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp)
        )

        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
            PeriodTabRow(
                periods = MonthPeriod.entries.toList(),
                selectedIndex = selectedPeriod.ordinal,
                onPeriodSelected = onPeriodSelected
            )
        }

        HistoryDateRangeRow(
            selected = selectedDateRange,
            onSelected = onDateRangeSelected,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp)
        )

        HistoryFilterRow(
            selected = selectedFilter,
            onSelected = onFilterSelected,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = if (availableCategories.isNotEmpty()) 6.dp else 8.dp)
        )

        if (availableCategories.isNotEmpty()) {
            HistoryCategoryRow(
                categories = availableCategories,
                selectedCategory = selectedCategory,
                onCategorySelected = onCategorySelected,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            )
        }

        when (uiState) {
            is UiState.Loading -> { /* shimmer */ }
            is UiState.Error -> Text(
                text = uiState.message,
                modifier = Modifier.padding(16.dp),
                color = MaterialTheme.colorScheme.error
            )
            is UiState.Success -> {
                val grouped = uiState.data
                if (grouped.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (hasActiveFilter) {
                                    "Nenhum lançamento encontrado para os filtros aplicados"
                                } else {
                                    "Nenhum lançamento encontrado"
                                },
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            if (hasActiveFilter) {
                                TextButton(onClick = onClearFilters) {
                                    Text("Limpar filtros")
                                }
                            }
                        }
                    }
                } else {
                    TransactionListUI(
                        groups = grouped,
                        canLoadMore = canLoadMore,
                        onLoadMore = onLoadMore,
                        onEdit = onEditTransaction,
                        onDelete = onDeleteTransaction,
                        onConfirmProjection = onConfirmProjection
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryFilterRow(
    selected: HistoryFilter,
    onSelected: (HistoryFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(HistoryFilter.entries, key = { it.name }) { filter ->
            HistoryFilterChip(
                filter = filter,
                selected = filter == selected,
                onClick = { onSelected(filter) }
            )
        }
    }
}

@Composable
private fun HistoryFilterChip(
    filter: HistoryFilter,
    selected: Boolean,
    onClick: () -> Unit
) {
    val semanticColors = MaterialTheme.comercioColors
    val targetContainer = if (!selected) {
        MaterialTheme.colorScheme.surface
    } else {
        when (filter) {
            HistoryFilter.ALL -> semanticColors.accentIndigo
            HistoryFilter.INCOME -> semanticColors.incomeContainer
            HistoryFilter.EXPENSE -> semanticColors.expenseContainer
            HistoryFilter.PROJECTED -> semanticColors.accentIndigo.copy(alpha = 0.16f)
        }
    }
    val targetContent = if (!selected) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        when (filter) {
            HistoryFilter.ALL -> Color.White
            HistoryFilter.INCOME -> semanticColors.incomeText
            HistoryFilter.EXPENSE -> semanticColors.expenseText
            HistoryFilter.PROJECTED -> semanticColors.accentIndigo
        }
    }
    val targetBorder = if (!selected) {
        semanticColors.cardBorder
    } else {
        when (filter) {
            HistoryFilter.ALL -> semanticColors.accentIndigo
            HistoryFilter.INCOME -> semanticColors.income.copy(alpha = 0.5f)
            HistoryFilter.EXPENSE -> semanticColors.expense.copy(alpha = 0.5f)
            HistoryFilter.PROJECTED -> semanticColors.accentIndigo.copy(alpha = 0.5f)
        }
    }

    val containerColor by animateColorAsState(
        targetValue = targetContainer,
        animationSpec = tween(180),
        label = "historyFilterBg"
    )
    val contentColor by animateColorAsState(
        targetValue = targetContent,
        animationSpec = tween(180),
        label = "historyFilterFg"
    )
    val borderColor by animateColorAsState(
        targetValue = targetBorder,
        animationSpec = tween(180),
        label = "historyFilterBorder"
    )

    Surface(
        modifier = Modifier
            .height(34.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 14.dp)
        ) {
            Text(
                text = filter.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = contentColor
            )
        }
    }
}

@Composable
private fun HistoryDateRangeRow(
    selected: HistoryDateRange,
    onSelected: (HistoryDateRange) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(HistoryDateRange.entries, key = { "date-range-${it.name}" }) { range ->
            HistoryDateRangeChip(
                label = range.label,
                selected = range == selected,
                onClick = { onSelected(range) }
            )
        }
    }
}

@Composable
private fun HistoryDateRangeChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val semanticColors = MaterialTheme.comercioColors
    val containerColor by animateColorAsState(
        targetValue = if (selected) semanticColors.accentIndigo else MaterialTheme.colorScheme.surface,
        animationSpec = tween(180),
        label = "historyDateRangeBg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(180),
        label = "historyDateRangeFg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) semanticColors.accentIndigo else semanticColors.cardBorder,
        animationSpec = tween(180),
        label = "historyDateRangeBorder"
    )

    Surface(
        modifier = Modifier
            .height(32.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 12.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = contentColor
            )
        }
    }
}

@Composable
private fun HistoryCategoryRow(
    categories: List<String>,
    selectedCategory: String?,
    onCategorySelected: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "category-all") {
            HistoryCategoryChip(
                label = "Todas",
                categoryForIcon = null,
                selected = selectedCategory == null,
                onClick = { onCategorySelected(null) }
            )
        }
        items(categories, key = { "category-${it.lowercase()}" }) { category ->
            HistoryCategoryChip(
                label = category,
                categoryForIcon = category,
                selected = selectedCategory != null &&
                    category.equals(selectedCategory, ignoreCase = true),
                onClick = { onCategorySelected(category) }
            )
        }
    }
}

@Composable
private fun HistoryCategoryChip(
    label: String,
    categoryForIcon: String?,
    selected: Boolean,
    onClick: () -> Unit
) {
    val semanticColors = MaterialTheme.comercioColors
    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            semanticColors.accentIndigo.copy(alpha = 0.16f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        animationSpec = tween(180),
        label = "historyCategoryBg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            semanticColors.accentIndigo
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(180),
        label = "historyCategoryFg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) {
            semanticColors.accentIndigo.copy(alpha = 0.5f)
        } else {
            semanticColors.cardBorder
        },
        animationSpec = tween(180),
        label = "historyCategoryBorder"
    )

    Surface(
        modifier = Modifier
            .height(32.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (categoryForIcon != null) {
                Icon(
                    imageVector = categoryIconFor(categoryForIcon),
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
