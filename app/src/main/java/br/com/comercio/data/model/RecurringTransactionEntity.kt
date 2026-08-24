package br.com.comercio.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.math.BigDecimal
import java.util.UUID

@Entity(
    tableName = "recurring_transactions",
    indices = [
        Index(value = ["active"]),
        Index(value = ["active", "dueDay"])
    ]
)
data class RecurringTransactionEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "name")
    val name: String,

    @ColumnInfo(name = "amount")
    val amount: BigDecimal,

    @ColumnInfo(name = "dueDay")
    val dueDay: Int,

    @ColumnInfo(name = "dueMonth")
    val dueMonth: Int? = null,

    @ColumnInfo(name = "category")
    val category: String,

    @ColumnInfo(name = "type")
    val type: TransactionType,

    @ColumnInfo(name = "frequency")
    val frequency: RecurringFrequency,

    @ColumnInfo(name = "active")
    val active: Boolean = true,

    @ColumnInfo(name = "lastProcessedPeriodKey")
    val lastProcessedPeriodKey: String? = null,

    @ColumnInfo(name = "lastProcessedAt")
    val lastProcessedAt: Long? = null,

    @ColumnInfo(name = "createdAt")
    val createdAt: Long = System.currentTimeMillis()
) {
    init {
        require(id.isNotBlank())
        require(name.isNotBlank())
        require(amount.signum() >= 0)
        require(amount.scale() <= 2)
        require(category.isNotBlank())
        require(dueDay in 1..31)
        require(dueMonth == null || dueMonth in 1..12)
    }

    companion object {
        fun create(
            name: String,
            amount: BigDecimal,
            dueDay: Int,
            category: String,
            type: TransactionType,
            frequency: RecurringFrequency,
            dueMonth: Int? = null
        ): RecurringTransactionEntity = RecurringTransactionEntity(
            id = UUID.randomUUID().toString(),
            name = name,
            amount = amount,
            dueDay = dueDay,
            dueMonth = dueMonth,
            category = category,
            type = type,
            frequency = frequency
        )
    }
}
