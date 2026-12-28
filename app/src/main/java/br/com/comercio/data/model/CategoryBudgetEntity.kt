package br.com.comercio.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import java.math.BigDecimal

@Entity(tableName = "category_budgets")
data class CategoryBudgetEntity(
    @PrimaryKey
    @ColumnInfo(name = "category")
    val category: String,

    @ColumnInfo(name = "monthlyLimitCents")
    val monthlyLimitCents: Long,

    @ColumnInfo(name = "updatedAt")
    val updatedAt: Long
) {
    init {
        require(category.isNotBlank()) { "category não pode estar em branco" }
        require(monthlyLimitCents > 0L) { "monthlyLimitCents deve ser positivo" }
    }

    fun monthlyLimitAmount(): BigDecimal = BigDecimal.valueOf(monthlyLimitCents, 2)
}
