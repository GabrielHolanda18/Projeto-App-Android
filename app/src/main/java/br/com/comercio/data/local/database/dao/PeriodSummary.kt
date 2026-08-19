package br.com.comercio.data.local.database.dao

import java.math.BigDecimal

data class PeriodSummary(
    val periodKey: String,
    val totalIncome: BigDecimal,
    val totalExpense: BigDecimal,
    val net: BigDecimal
) {
    val isSurplus: Boolean get() = net.signum() >= 0
}