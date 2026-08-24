package br.com.comercio.data.repository

import androidx.room.withTransaction
import br.com.comercio.data.local.database.dao.RecurringExclusionDao
import br.com.comercio.data.local.database.dao.RecurringTransactionDao
import br.com.comercio.data.local.database.dao.RecurringTransactionVersionDao
import br.com.comercio.data.local.database.dao.TransactionDao
import br.com.comercio.data.local.database.AppDatabase
import br.com.comercio.data.model.RecurringExclusionEntity
import br.com.comercio.data.model.RecurringTransactionEntity
import br.com.comercio.data.model.RecurringTransactionVersionEntity
import br.com.comercio.data.model.TransactionEntity
import br.com.comercio.domain.recurring.RecurringDescription
import br.com.comercio.domain.recurring.RecurringPeriodKey
import br.com.comercio.domain.repository.RecurringTransactionRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext

class RecurringTransactionRepositoryImpl(
    private val recurringDao: RecurringTransactionDao,
    private val versionDao: RecurringTransactionVersionDao,
    private val transactionDao: TransactionDao,
    private val exclusionDao: RecurringExclusionDao,
    private val database: AppDatabase
) : RecurringTransactionRepository {

    override fun observeAll(): Flow<List<RecurringTransactionEntity>> =
        recurringDao.observeAll().combine(versionDao.observeAll()) { templates, versions ->
            mergeCurrentVersions(templates, versions)
        }

    override fun observeActive(): Flow<List<RecurringTransactionEntity>> =
        recurringDao.observeActive().combine(versionDao.observeAll()) { templates, versions ->
            mergeCurrentVersions(templates, versions)
        }

    override suspend fun getById(id: String): RecurringTransactionEntity? =
        withContext(Dispatchers.IO) { recurringDao.getById(id) }

    override suspend fun getVersionAt(id: String, timestamp: Long): RecurringTransactionVersionEntity? =
        withContext(Dispatchers.IO) { versionDao.getAt(id, timestamp) }

    override suspend fun getActive(): List<RecurringTransactionEntity> =
        withContext(Dispatchers.IO) { recurringDao.getActive() }

    override suspend fun getActiveDue(dayOfMonth: Int, dayOfWeek: Int): List<RecurringTransactionEntity> =
        withContext(Dispatchers.IO) { recurringDao.getActiveDue(dayOfMonth, dayOfWeek) }

    override suspend fun insert(entity: RecurringTransactionEntity): Long =
        withContext(Dispatchers.IO) {
            database.withTransaction {
                val id = recurringDao.insert(entity)
                versionDao.insert(RecurringTransactionVersionEntity.from(entity, entity.createdAt))
                id
            }
        }

    override suspend fun update(entity: RecurringTransactionEntity) =
        withContext(Dispatchers.IO) { recurringDao.update(entity) }

    override suspend fun deleteById(id: String): Int =
        withContext(Dispatchers.IO) {
            database.withTransaction {
                exclusionDao.deleteByRecurringId(id)
                versionDao.deleteByRecurringId(id)
                recurringDao.deleteById(id)
            }
        }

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
                } else if (exclusionDao.exists(entity.id, periodKey) > 0 ||
                    transactionDao.existsForRecurringPeriod(entity.id, periodKey) > 0
                ) {
                    false
                } else {
                    val effective = versionDao.getAt(entity.id, processedAt)
                        ?.asRecurring(entity) ?: entity
                    transactionDao.insert(
                        TransactionEntity.create(
                            type = effective.type,
                            amount = effective.amount,
                            category = effective.category,
                            description = RecurringDescription.generated(effective.name),
                            recurringTransactionId = entity.id,
                            recurringPeriodKey = periodKey
                        )
                    )
                    recurringDao.markProcessed(entity.id, periodKey, processedAt)
                    true
                }
            }
            if (processed) TransactionInvalidation.signal()
            processed
        }

    override suspend fun materialize(recurringId: String, timestamp: Long, periodKey: String): Boolean =
        withContext(Dispatchers.IO) {
            val processed = database.withTransaction {
                val entity = recurringDao.getById(recurringId)
                if (entity == null || !entity.active || entity.lastProcessedPeriodKey == periodKey) {
                    false
                } else if (exclusionDao.exists(entity.id, periodKey) > 0 ||
                    transactionDao.existsForRecurringPeriod(entity.id, periodKey) > 0
                ) {
                    false
                } else {
                    val effective = versionDao.getAt(entity.id, timestamp)
                        ?.asRecurring(entity) ?: entity
                    transactionDao.insert(
                        TransactionEntity.create(
                            type = effective.type,
                            amount = effective.amount,
                            category = effective.category,
                            description = RecurringDescription.generated(effective.name),
                            recurringTransactionId = entity.id,
                            recurringPeriodKey = periodKey
                        )
                    )
                    recurringDao.markProcessed(entity.id, periodKey, timestamp)
                    true
                }
            }
            if (processed) TransactionInvalidation.signal()
            processed
        }

    override suspend fun materializeProjection(
        recurringId: String,
        timestamp: Long
    ): Boolean = withContext(Dispatchers.IO) {
        val calendar = java.util.Calendar.getInstance().apply { timeInMillis = timestamp }
        val processed = database.withTransaction {
            val entity = recurringDao.getById(recurringId) ?: return@withTransaction false
            val periodKey = RecurringPeriodKey.forTimestamp(entity.frequency, calendar)
            if (!entity.active || entity.lastProcessedPeriodKey == periodKey) {
                false
            } else if (exclusionDao.exists(entity.id, periodKey) > 0 ||
                transactionDao.existsForRecurringPeriod(entity.id, periodKey) > 0
            ) {
                false
            } else {
                val effective = versionDao.getAt(entity.id, timestamp)
                    ?.asRecurring(entity) ?: entity
                transactionDao.insert(
                    TransactionEntity.create(
                        type = effective.type,
                        amount = effective.amount,
                        category = effective.category,
                        timestamp = timestamp,
                        description = RecurringDescription.generated(effective.name),
                        recurringTransactionId = entity.id,
                        recurringPeriodKey = periodKey
                    )
                )
                recurringDao.markProcessed(entity.id, periodKey, System.currentTimeMillis())
                true
            }
        }
        if (processed) TransactionInvalidation.signal()
        processed
    }

    override suspend fun insertTransactionAndTemplate(
        transaction: TransactionEntity,
        template: RecurringTransactionEntity
    ) = withContext(Dispatchers.IO) {
        database.withTransaction {
            recurringDao.insert(template)
            versionDao.insert(RecurringTransactionVersionEntity.from(template, template.createdAt))
            transactionDao.insert(transaction)
        }
        TransactionInvalidation.signal()
    }

    override suspend fun updateTransactionAndInsertTemplate(
        transaction: TransactionEntity,
        template: RecurringTransactionEntity
    ) = withContext(Dispatchers.IO) {
        database.withTransaction {
            transactionDao.update(transaction)
            recurringDao.insert(template)
            versionDao.insert(RecurringTransactionVersionEntity.from(template, template.createdAt))
        }
        TransactionInvalidation.signal()
    }

    override suspend fun updateTransactionAndTemplate(
        transaction: TransactionEntity,
        template: RecurringTransactionEntity
    ) = withContext(Dispatchers.IO) {
        database.withTransaction {
            transactionDao.update(transaction)
            recurringDao.update(template)
            versionDao.insert(RecurringTransactionVersionEntity.from(template, template.createdAt))
        }
        TransactionInvalidation.signal()
    }

    override suspend fun updateTransactionAndVersion(
        transaction: TransactionEntity,
        version: RecurringTransactionVersionEntity
    ) = withContext(Dispatchers.IO) {
        database.withTransaction {
            transactionDao.update(transaction)
            versionDao.insert(version)
        }
        TransactionInvalidation.signal()
    }

    override suspend fun updateVersion(version: RecurringTransactionVersionEntity) =
        withContext(Dispatchers.IO) {
            versionDao.insert(version)
            TransactionInvalidation.signal()
        }

    override suspend fun updateTransactionAndDeactivateTemplate(
        transaction: TransactionEntity,
        recurringId: String
    ) = withContext(Dispatchers.IO) {
        database.withTransaction {
            transactionDao.update(transaction)
            recurringDao.setActive(recurringId, false)
        }
        TransactionInvalidation.signal()
    }

    override fun observeExclusions(): Flow<Set<String>> =
        exclusionDao.observeAll().map { list ->
            list.mapTo(mutableSetOf()) { "${it.recurringId}|${it.periodKey}" }
        }

    override suspend fun excludePeriod(recurringId: String, periodKey: String) =
        withContext(Dispatchers.IO) {
            exclusionDao.insert(RecurringExclusionEntity(recurringId, periodKey))
        }

    private fun mergeCurrentVersions(
        templates: List<RecurringTransactionEntity>,
        versions: List<RecurringTransactionVersionEntity>
    ): List<RecurringTransactionEntity> {
        val now = System.currentTimeMillis()
        val currentVersions = versions
            .groupBy { it.recurringId }
            .mapValues { (_, recurringVersions) ->
                recurringVersions
                    .asSequence()
                    .filter { it.effectiveAt <= now }
                    .maxByOrNull { it.effectiveAt }
            }
        return templates.map { template ->
            currentVersions[template.id]
                ?.asRecurring(template)
                ?: template
        }
    }
}
