package br.com.comercio.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity

@Entity(
    tableName = "recurring_exclusions",
    primaryKeys = ["recurringId", "periodKey"]
)
data class RecurringExclusionEntity(
    @ColumnInfo(name = "recurringId")
    val recurringId: String,
    @ColumnInfo(name = "periodKey")
    val periodKey: String
)
