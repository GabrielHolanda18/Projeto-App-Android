package br.com.comercio.data.local.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import br.com.comercio.data.model.TransactionEntity
import br.com.comercio.data.model.TransactionType
import kotlinx.coroutines.flow.Flow

@Dao
abstract class TransactionDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    abstract suspend fun insert(transaction: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertIfAbsent(transaction: TransactionEntity): Long

    @Update
    abstract suspend fun update(transaction: TransactionEntity)

    @Delete
    abstract suspend fun delete(transaction: TransactionEntity)

    @Query("SELECT * FROM transactions WHERE id = :id")
    abstract suspend fun getById(id: String): TransactionEntity?

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC")
    abstract fun observeAll(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC LIMIT :limit")
    abstract fun observeLatest(limit: Int): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC LIMIT :limit")
    abstract fun observeRecent(limit: Int = 5): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE type = :type ORDER BY timestamp DESC")
    abstract fun observeByType(type: TransactionType): Flow<List<TransactionEntity>>

    @Query(
        "SELECT * FROM transactions WHERE timestamp >= :start AND timestamp < :end ORDER BY timestamp DESC"
    )
    abstract fun observeBetween(start: Long, end: Long): Flow<List<TransactionEntity>>

    @Query("SELECT category FROM transactions GROUP BY category COLLATE NOCASE ORDER BY category COLLATE NOCASE ASC")
    abstract fun observeCategories(): Flow<List<String>>

    @Query("DELETE FROM transactions WHERE id = :id")
    abstract suspend fun deleteById(id: String): Int

    @Query("SELECT COUNT(*) FROM transactions")
    abstract suspend fun count(): Int

    @Query("SELECT COUNT(*) FROM transactions WHERE id = :id")
    abstract suspend fun exists(id: String): Int

    @Query(
        "SELECT COUNT(*) FROM transactions " +
            "WHERE recurringTransactionId = :recurringId AND recurringPeriodKey = :periodKey"
    )
    abstract suspend fun existsForRecurringPeriod(recurringId: String, periodKey: String): Int

    @Transaction
    open suspend fun applyBatch(transactions: List<TransactionEntity>) {
        transactions.forEach { insert(it) }
    }
}
