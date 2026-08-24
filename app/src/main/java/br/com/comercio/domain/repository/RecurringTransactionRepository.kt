package br.com.comercio.domain.repository

import br.com.comercio.data.model.RecurringTransactionEntity
import br.com.comercio.data.model.RecurringTransactionVersionEntity
import br.com.comercio.data.model.TransactionEntity
import kotlinx.coroutines.flow.Flow

interface RecurringTransactionRepository {
    fun observeAll(): Flow<List<RecurringTransactionEntity>>
    fun observeActive(): Flow<List<RecurringTransactionEntity>>
    suspend fun getById(id: String): RecurringTransactionEntity?
    suspend fun getVersionAt(id: String, timestamp: Long): RecurringTransactionVersionEntity?
    suspend fun getActive(): List<RecurringTransactionEntity>
    suspend fun getActiveDue(dayOfMonth: Int, dayOfWeek: Int): List<RecurringTransactionEntity>
    suspend fun insert(entity: RecurringTransactionEntity): Long
    suspend fun update(entity: RecurringTransactionEntity)
    suspend fun deleteById(id: String): Int
    suspend fun setActive(id: String, active: Boolean)
    suspend fun markProcessed(id: String, periodKey: String, processedAt: Long)
    suspend fun processDue(id: String, periodKey: String, processedAt: Long): Boolean
    suspend fun materialize(recurringId: String, timestamp: Long, periodKey: String): Boolean
    suspend fun materializeProjection(recurringId: String, timestamp: Long): Boolean
    suspend fun insertTransactionAndTemplate(
        transaction: TransactionEntity,
        template: RecurringTransactionEntity
    )
    suspend fun updateTransactionAndInsertTemplate(
        transaction: TransactionEntity,
        template: RecurringTransactionEntity
    )
    suspend fun updateTransactionAndTemplate(
        transaction: TransactionEntity,
        template: RecurringTransactionEntity
    )
    suspend fun updateTransactionAndVersion(
        transaction: TransactionEntity,
        version: RecurringTransactionVersionEntity
    )
    suspend fun updateVersion(version: RecurringTransactionVersionEntity)
    suspend fun updateTransactionAndDeactivateTemplate(
        transaction: TransactionEntity,
        recurringId: String
    )
    fun observeExclusions(): Flow<Set<String>>
    suspend fun excludePeriod(recurringId: String, periodKey: String)
}
