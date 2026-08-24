package br.com.comercio.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import java.math.BigDecimal

@Entity(
    tableName = "recurring_transaction_versions",
    primaryKeys = ["recurringId", "effectiveAt"],
    indices = [Index(value = ["recurringId", "effectiveAt"])]
)
data class RecurringTransactionVersionEntity(
    @ColumnInfo(name = "recurringId")
    val recurringId: String,

    @ColumnInfo(name = "effectiveAt")
    val effectiveAt: Long,

    @ColumnInfo(name = "name")
    val name: String,

    @ColumnInfo(name = "amount")
    val amount: BigDecimal,

    @ColumnInfo(name = "dueDay")
    val dueDay: Int,

    @ColumnInfo(name = "dueMonth")
    val dueMonth: Int?,

    @ColumnInfo(name = "category")
    val category: String,

    @ColumnInfo(name = "type")
    val type: TransactionType,

    @ColumnInfo(name = "frequency")
    val frequency: RecurringFrequency
) {
    fun asRecurring(base: RecurringTransactionEntity): RecurringTransactionEntity = base.copy(
        name = name,
        amount = amount,
        dueDay = dueDay,
        dueMonth = dueMonth,
        category = category,
        type = type,
        frequency = frequency
    )

    companion object {
        fun from(template: RecurringTransactionEntity, effectiveAt: Long) =
            RecurringTransactionVersionEntity(
                recurringId = template.id,
                effectiveAt = effectiveAt,
                name = template.name,
                amount = template.amount,
                dueDay = template.dueDay,
                dueMonth = template.dueMonth,
                category = template.category,
                type = template.type,
                frequency = template.frequency
            )
    }
}
