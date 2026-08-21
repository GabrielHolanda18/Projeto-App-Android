package br.com.comercio.domain.repository

import br.com.comercio.data.model.RecurringTransactionEntity
import kotlinx.coroutines.flow.Flow

interface RecurringTransactionRepository {
    fun observeAll(): Flow<List<RecurringTransactionEntity>>
    suspend fun getById(id: String): RecurringTransactionEntity?
    suspend fun getActive(): List<RecurringTransactionEntity>
    suspend fun insert(entity: RecurringTransactionEntity): Long
    suspend fun update(entity: RecurringTransactionEntity)
    suspend fun deleteById(id: String): Int
    suspend fun setActive(id: String, active: Boolean)
    suspend fun markProcessed(id: String, periodKey: String, processedAt: Long)
    suspend fun processDue(id: String, periodKey: String, processedAt: Long): Boolean
}
