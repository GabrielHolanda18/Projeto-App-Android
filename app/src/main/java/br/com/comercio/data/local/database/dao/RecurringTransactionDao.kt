package br.com.comercio.data.local.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import br.com.comercio.data.model.RecurringTransactionEntity
import kotlinx.coroutines.flow.Flow

@Dao
abstract class RecurringTransactionDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    abstract suspend fun insert(entity: RecurringTransactionEntity): Long

    @Update
    abstract suspend fun update(entity: RecurringTransactionEntity)

    @Query("DELETE FROM recurring_transactions WHERE id = :id")
    abstract suspend fun deleteById(id: String): Int

    @Query("SELECT * FROM recurring_transactions WHERE id = :id")
    abstract suspend fun getById(id: String): RecurringTransactionEntity?

    @Query("SELECT * FROM recurring_transactions ORDER BY name COLLATE NOCASE ASC")
    abstract fun observeAll(): Flow<List<RecurringTransactionEntity>>

    @Query("SELECT * FROM recurring_transactions WHERE active = 1")
    abstract suspend fun getActive(): List<RecurringTransactionEntity>

    @Query(
        "UPDATE recurring_transactions " +
        "SET lastProcessedPeriodKey = :periodKey, lastProcessedAt = :processedAt WHERE id = :id"
    )
    abstract suspend fun markProcessed(id: String, periodKey: String, processedAt: Long)

    @Query("UPDATE recurring_transactions SET active = :active WHERE id = :id")
    abstract suspend fun setActive(id: String, active: Boolean)

    @Query(
        "SELECT * FROM recurring_transactions WHERE active = 1 AND (" +
        "(frequency != 'WEEKLY' AND dueDay = :dayOfMonth) OR " +
        "(frequency = 'WEEKLY' AND dueDay = :dayOfWeek))"
    )
    abstract suspend fun getActiveDue(dayOfMonth: Int, dayOfWeek: Int): List<RecurringTransactionEntity>

    @Query("SELECT * FROM recurring_transactions WHERE active = 1")
    abstract fun observeActive(): Flow<List<RecurringTransactionEntity>>
}
