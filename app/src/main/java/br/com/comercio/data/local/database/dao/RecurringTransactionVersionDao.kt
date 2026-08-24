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

    @Query(
        """
        SELECT version.*
        FROM recurring_transaction_versions AS version
        WHERE version.effectiveAt = (
            SELECT MAX(candidate.effectiveAt)
            FROM recurring_transaction_versions AS candidate
            WHERE candidate.recurringId = version.recurringId
              AND candidate.effectiveAt <= :timestamp
        )
        """
    )
    abstract fun observeCurrent(timestamp: Long): Flow<List<RecurringTransactionVersionEntity>>

    @Query(
        """
        SELECT version.*
        FROM recurring_transaction_versions AS version
        WHERE version.recurringId IN (:recurringIds)
          AND version.effectiveAt < :endExclusive
          AND (
              version.effectiveAt >= :startInclusive
              OR version.effectiveAt = (
                  SELECT MAX(previous.effectiveAt)
                  FROM recurring_transaction_versions AS previous
                  WHERE previous.recurringId = version.recurringId
                    AND previous.effectiveAt < :startInclusive
              )
          )
        ORDER BY version.recurringId, version.effectiveAt
        """
    )
    abstract fun observeRelevant(
        recurringIds: List<String>,
        startInclusive: Long,
        endExclusive: Long
    ): Flow<List<RecurringTransactionVersionEntity>>

    @Query("DELETE FROM recurring_transaction_versions WHERE recurringId = :recurringId")
    abstract suspend fun deleteByRecurringId(recurringId: String)
}
