package br.com.comercio.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.math.BigDecimal
import java.util.UUID

@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["category"]),
        Index(value = ["timestamp"]),
        Index(value = ["type", "timestamp"]),
        Index(value = ["recurringTransactionId", "recurringPeriodKey"], unique = true)
    ]
)
data class TransactionEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "type")
    val type: TransactionType,

    @ColumnInfo(name = "amount")
    val amount: BigDecimal,

    @ColumnInfo(name = "category")
    val category: String,

    @ColumnInfo(name = "timestamp")
    val timestamp: Long,

    @ColumnInfo(name = "description")
    val description: String,

    @ColumnInfo(name = "recurringTransactionId")
    val recurringTransactionId: String? = null,

    @ColumnInfo(name = "recurringPeriodKey")
    val recurringPeriodKey: String? = null
) {
    init {
        require(id.isNotBlank()) { "id não pode estar em branco" }
        require(amount.signum() >= 0) { "amount deve ser não-negativo" }
        require(amount.scale() <= 2) { "amount deve ter no máximo duas casas decimais" }
        require(category.isNotBlank()) { "category não pode estar em branco" }
    }

    companion object {
        fun create(
            type: TransactionType,
            amount: BigDecimal,
            category: String,
            timestamp: Long = System.currentTimeMillis(),
            description: String = "",
            recurringTransactionId: String? = null,
            recurringPeriodKey: String? = null
        ): TransactionEntity = TransactionEntity(
            id = UUID.randomUUID().toString(),
            type = type,
            amount = amount,
            category = category,
            timestamp = timestamp,
            description = description,
            recurringTransactionId = recurringTransactionId,
            recurringPeriodKey = recurringPeriodKey
        )
    }
}
