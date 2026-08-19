package br.com.comercio.data.local.database.dao

import java.math.BigDecimal

data class PeriodTotals(
    val totalIncome: BigDecimal,
    val totalExpense: BigDecimal,
    val net: BigDecimal
)