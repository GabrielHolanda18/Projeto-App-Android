package br.com.comercio.data.local.database

import androidx.room.TypeConverter
import br.com.comercio.data.model.RecurringFrequency
import br.com.comercio.data.model.TransactionType
import java.math.BigDecimal

class Converters {

    @TypeConverter
    fun transactionTypeToString(value: TransactionType?): String? = value?.name

    @TypeConverter
    fun stringToTransactionType(value: String?): TransactionType? =
        value?.let(TransactionType::valueOf)

    @TypeConverter
    fun bigDecimalToCents(value: BigDecimal?): Long? = value?.let {
        require(it.scale() <= 2) { "Valor monetário deve ter no máximo duas casas decimais." }
        it.movePointRight(2).longValueExact()
    }

    @TypeConverter
    fun centsToBigDecimal(value: Long?): BigDecimal? = value?.let { BigDecimal.valueOf(it, 2) }

    @TypeConverter
    fun recurringFrequencyToString(value: RecurringFrequency?): String? = value?.name

    @TypeConverter
    fun stringToRecurringFrequency(value: String?): RecurringFrequency? =
        value?.let(RecurringFrequency::valueOf)
}
