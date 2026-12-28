package br.com.comercio.presentation.ui.features.dashboard

import br.com.comercio.data.model.TransactionEntity
import java.math.BigDecimal

data class DashboardSlice(
    val categoryKey: String,
    val value: BigDecimal,
    val fraction: Float
)

data class DashboardData(
    val income: BigDecimal,
    val expense: BigDecimal,
    val projectedIncome: BigDecimal,
    val projectedExpense: BigDecimal,
    val totalIncome: BigDecimal,
    val totalExpense: BigDecimal,
    val projectedNet: BigDecimal,
    val slices: List<DashboardSlice>,
    val recentTransactions: List<TransactionEntity> = emptyList()
)
