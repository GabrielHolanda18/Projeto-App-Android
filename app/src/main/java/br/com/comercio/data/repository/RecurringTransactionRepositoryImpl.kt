package br.com.comercio.data.repository

import androidx.room.withTransaction
import br.com.comercio.data.local.database.dao.RecurringTransactionDao
import br.com.comercio.data.local.database.dao.TransactionDao
import br.com.comercio.data.local.database.AppDatabase
import br.com.comercio.data.model.RecurringTransactionEntity
import br.com.comercio.data.model.TransactionEntity
import br.com.comercio.domain.repository.RecurringTransactionRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class RecurringTransactionRepositoryImpl(
    private val recurringDao: RecurringTransactionDao,
    private val transactionDao: TransactionDao,
    private val database: AppDatabase
) : RecurringTransactionRepository {

    override fun observeAll(): Flow<List<RecurringTransactionEntity>> = recurringDao.observeAll()

    override suspend fun getById(id: String): RecurringTransactionEntity? =
        withContext(Dispatchers.IO) { recurringDao.getById(id) }

    override suspend fun getActive(): List<RecurringTransactionEntity> =
        withContext(Dispatchers.IO) { recurringDao.getActive() }

    override suspend fun insert(entity: RecurringTransactionEntity): Long =
        withContext(Dispatchers.IO) { recurringDao.insert(entity) }

    override suspend fun update(entity: RecurringTransactionEntity) =
        withContext(Dispatchers.IO) { recurringDao.update(entity) }

    override suspend fun deleteById(id: String): Int =
        withContext(Dispatchers.IO) { recurringDao.deleteById(id) }

    override suspend fun setActive(id: String, active: Boolean) =
        withContext(Dispatchers.IO) { recurringDao.setActive(id, active) }

    override suspend fun markProcessed(id: String, periodKey: String, processedAt: Long) =
        withContext(Dispatchers.IO) { recurringDao.markProcessed(id, periodKey, processedAt) }

    override suspend fun processDue(id: String, periodKey: String, processedAt: Long): Boolean =
        withContext(Dispatchers.IO) {
            val processed = database.withTransaction {
                val entity = recurringDao.getById(id)
                if (entity == null || !entity.active || entity.lastProcessedPeriodKey == periodKey) {
                    false
                } else {
                    transactionDao.insert(
                        TransactionEntity.create(
                            type = entity.type,
                            amount = entity.amount,
                            category = entity.category,
                            description = "${entity.name} (recorrência automática)",
                            recurringTransactionId = entity.id
                        )
                    )
                    recurringDao.markProcessed(entity.id, periodKey, processedAt)
                    true
                }
            }
            if (processed) TransactionInvalidation.signal()
            processed
        }
}
