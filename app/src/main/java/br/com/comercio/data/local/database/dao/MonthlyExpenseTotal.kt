package br.com.comercio.data.local.database.dao

import java.math.BigDecimal

data class MonthlyExpenseTotal(
    val periodKey: String,
    val total: BigDecimal
)
