package br.com.comercio.presentation.ui.features.history

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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

@OptIn(ExperimentalMaterial3Api::class)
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
    val sheetFilterCount = countActiveHistoryFilters(
        searchQuery = "",
        selectedFilter = selectedFilter,
        selectedCategory = selectedCategory,
        selectedDateRange = selectedDateRange
    )
    val hasActiveFilter = activeFilterCount > 0
    var showFiltersSheet by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        SearchBarUI(
            value = searchQuery,
            onValueChange = onSearchQueryChanged,
            hasActiveFilters = hasActiveFilter,
            activeFilterCount = sheetFilterCount,
            onClearFilters = onClearFilters,
            onOpenFilters = { showFiltersSheet = true },
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 6.dp)
        )

        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
            PeriodTabRow(
                periods = MonthPeriod.entries.toList(),
                selectedIndex = selectedPeriod.ordinal,
                onPeriodSelected = onPeriodSelected
            )
        }

        if (sheetFilterCount > 0) {
            ActiveFiltersSummaryRow(
                selectedFilter = selectedFilter,
                selectedDateRange = selectedDateRange,
                selectedCategory = selectedCategory,
                onClearFilter = { onFilterSelected(HistoryFilter.ALL) },
                onClearDateRange = { onDateRangeSelected(HistoryDateRange.ALL) },
                onClearCategory = { onCategorySelected(null) },
                onClearAll = {
                    onFilterSelected(HistoryFilter.ALL)
                    onDateRangeSelected(HistoryDateRange.ALL)
                    onCategorySelected(null)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 4.dp)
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

    if (showFiltersSheet) {
        HistoryFiltersBottomSheet(
            selectedFilter = selectedFilter,
            selectedDateRange = selectedDateRange,
            selectedCategory = selectedCategory,
            availableCategories = availableCategories,
            hasActiveSheetFilters = sheetFilterCount > 0,
            onFilterSelected = onFilterSelected,
            onDateRangeSelected = onDateRangeSelected,
            onCategorySelected = onCategorySelected,
            onClearSheetFilters = {
                onFilterSelected(HistoryFilter.ALL)
                onDateRangeSelected(HistoryDateRange.ALL)
                onCategorySelected(null)
            },
            onDismiss = { showFiltersSheet = false }
        )
    }
}

@Composable
private fun ActiveFiltersSummaryRow(
    selectedFilter: HistoryFilter,
    selectedDateRange: HistoryDateRange,
    selectedCategory: String?,
    onClearFilter: () -> Unit,
    onClearDateRange: () -> Unit,
    onClearCategory: () -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semanticColors = MaterialTheme.comercioColors
    LazyRow(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selectedFilter != HistoryFilter.ALL) {
            item(key = "active-type") {
                RemovableFilterChip(
                    label = selectedFilter.label,
                    onRemove = onClearFilter
                )
            }
        }
        if (selectedDateRange != HistoryDateRange.ALL) {
            item(key = "active-range") {
                RemovableFilterChip(
                    label = selectedDateRange.label,
                    onRemove = onClearDateRange
                )
            }
        }
        if (!selectedCategory.isNullOrBlank()) {
            item(key = "active-category") {
                RemovableFilterChip(
                    label = selectedCategory,
                    onRemove = onClearCategory
                )
            }
        }
        item(key = "active-clear-all") {
            Text(
                text = "Limpar",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = semanticColors.accentIndigo,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onClearAll)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun RemovableFilterChip(
    label: String,
    onRemove: () -> Unit
) {
    val semanticColors = MaterialTheme.comercioColors
    Surface(
        modifier = Modifier
            .height(30.dp)
            .clip(CircleShape)
            .clickable(onClick = onRemove),
        shape = CircleShape,
        color = semanticColors.accentIndigo.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, semanticColors.accentIndigo.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = semanticColors.accentIndigo,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = "Remover filtro $label",
                tint = semanticColors.accentIndigo,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun HistoryFiltersBottomSheet(
    selectedFilter: HistoryFilter,
    selectedDateRange: HistoryDateRange,
    selectedCategory: String?,
    availableCategories: List<String>,
    hasActiveSheetFilters: Boolean,
    onFilterSelected: (HistoryFilter) -> Unit,
    onDateRangeSelected: (HistoryDateRange) -> Unit,
    onCategorySelected: (String?) -> Unit,
    onClearSheetFilters: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val semanticColors = MaterialTheme.comercioColors

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Filtros",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (hasActiveSheetFilters) {
                    TextButton(onClick = onClearSheetFilters) {
                        Text(
                            text = "Limpar tudo",
                            color = semanticColors.accentIndigo
                        )
                    }
                }
            }

            FilterSectionTitle("Tipo de lançamento")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HistoryFilter.entries.forEach { filter ->
                    HistoryFilterChip(
                        filter = filter,
                        selected = filter == selectedFilter,
                        onClick = { onFilterSelected(filter) }
                    )
                }
            }

            HorizontalDivider(color = semanticColors.cardBorder.copy(alpha = 0.6f))

            FilterSectionTitle("Período rápido")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HistoryDateRange.entries.forEach { range ->
                    HistoryDateRangeChip(
                        label = range.label,
                        selected = range == selectedDateRange,
                        onClick = { onDateRangeSelected(range) }
                    )
                }
            }

            if (availableCategories.isNotEmpty()) {
                HorizontalDivider(color = semanticColors.cardBorder.copy(alpha = 0.6f))

                FilterSectionTitle("Categoria")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HistoryCategoryChip(
                        label = "Todas",
                        categoryForIcon = null,
                        selected = selectedCategory == null,
                        onClick = { onCategorySelected(null) }
                    )
                    availableCategories.forEach { category ->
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

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = semanticColors.accentIndigo,
                    contentColor = Color.White
                )
            ) {
                Text(
                    text = "Ver resultados",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun FilterSectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun HistoryFilterChip(
    filter: HistoryFilter,
    selected: Boolean,
    onClick: () -> Unit
) {
    val semanticColors = MaterialTheme.comercioColors
    val targetContainer = if (!selected) {
        MaterialTheme.colorScheme.background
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
            .height(36.dp)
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
private fun HistoryDateRangeChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val semanticColors = MaterialTheme.comercioColors
    val containerColor by animateColorAsState(
        targetValue = if (selected) semanticColors.accentIndigo else MaterialTheme.colorScheme.background,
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
            .height(36.dp)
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
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = contentColor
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
            MaterialTheme.colorScheme.background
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
            .height(36.dp)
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
