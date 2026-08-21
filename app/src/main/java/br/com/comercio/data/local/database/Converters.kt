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
    fun bigDecimalToString(value: BigDecimal?): String? = value?.toPlainString()

    @TypeConverter
    fun stringToBigDecimal(value: String?): BigDecimal? = value?.toBigDecimal()

    @TypeConverter
    fun recurringFrequencyToString(value: RecurringFrequency?): String? = value?.name

    @TypeConverter
    fun stringToRecurringFrequency(value: String?): RecurringFrequency? =
        value?.let(RecurringFrequency::valueOf)
}