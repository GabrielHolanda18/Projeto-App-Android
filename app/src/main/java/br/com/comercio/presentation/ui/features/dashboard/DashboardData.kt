package br.com.comercio.presentation.ui.features.dashboard

import java.math.BigDecimal

data class DashboardSlice(
    val categoryKey: String,
    val value: BigDecimal,
    val fraction: Float
)

data class DashboardData(
    val income: BigDecimal,
    val expense: BigDecimal,
    val net: BigDecimal,
    val slices: List<DashboardSlice>
)