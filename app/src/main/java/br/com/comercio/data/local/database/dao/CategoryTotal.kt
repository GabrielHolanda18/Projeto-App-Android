package br.com.comercio.data.local.database.dao

import java.math.BigDecimal

data class CategoryTotal(
    val categoryKey: String,
    val total: BigDecimal
)