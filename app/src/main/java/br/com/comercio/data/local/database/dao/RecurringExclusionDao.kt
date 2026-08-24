package br.com.comercio.data.local.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import br.com.comercio.data.model.RecurringExclusionEntity
import kotlinx.coroutines.flow.Flow

@Dao
abstract class RecurringExclusionDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insert(entity: RecurringExclusionEntity)

    @Query("SELECT * FROM recurring_exclusions")
    abstract fun observeAll(): Flow<List<RecurringExclusionEntity>>

    @Query("SELECT * FROM recurring_exclusions WHERE recurringId IN (:recurringIds)")
    abstract fun observeForRecurringIds(
        recurringIds: List<String>
    ): Flow<List<RecurringExclusionEntity>>

    @Query(
        "SELECT COUNT(*) FROM recurring_exclusions " +
        "WHERE recurringId = :id AND periodKey = :periodKey"
    )
    abstract suspend fun exists(id: String, periodKey: String): Int

    @Query(
        "DELETE FROM recurring_exclusions " +
        "WHERE recurringId = :id AND periodKey = :periodKey"
    )
    abstract suspend fun delete(id: String, periodKey: String)

    @Query("DELETE FROM recurring_exclusions WHERE recurringId = :id")
    abstract suspend fun deleteByRecurringId(id: String): Int
}
