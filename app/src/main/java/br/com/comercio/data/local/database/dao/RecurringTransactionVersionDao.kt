package br.com.comercio.data.local.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import br.com.comercio.data.model.RecurringTransactionVersionEntity
import kotlinx.coroutines.flow.Flow

@Dao
abstract class RecurringTransactionVersionDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insert(entity: RecurringTransactionVersionEntity)

    @Query(
        "SELECT * FROM recurring_transaction_versions " +
            "WHERE recurringId = :recurringId AND effectiveAt <= :timestamp " +
            "ORDER BY effectiveAt DESC LIMIT 1"
    )
    abstract suspend fun getAt(recurringId: String, timestamp: Long): RecurringTransactionVersionEntity?

    @Query("SELECT * FROM recurring_transaction_versions")
    abstract fun observeAll(): Flow<List<RecurringTransactionVersionEntity>>

    @Query("DELETE FROM recurring_transaction_versions WHERE recurringId = :recurringId")
    abstract suspend fun deleteByRecurringId(recurringId: String)
}
