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
import java.util.Calendar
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
            mergeCurrentVersions(templates, versions, System.currentTimeMillis())
        }

    override fun observeActive(): Flow<List<RecurringTransactionEntity>> =
        recurringDao.observeActive().combine(versionDao.observeAll()) { templates, versions ->
            mergeCurrentVersions(templates, versions, System.currentTimeMillis())
        }

    override suspend fun getById(id: String): RecurringTransactionEntity? =
        withContext(Dispatchers.IO) { recurringDao.getById(id) }

    override suspend fun getVersionAt(id: String, timestamp: Long): RecurringTransactionVersionEntity? =
        withContext(Dispatchers.IO) { versionDao.getAt(id, timestamp) }

    override suspend fun getActive(): List<RecurringTransactionEntity> =
        withContext(Dispatchers.IO) { recurringDao.getActive() }

    override suspend fun getActiveDue(dayOfMonth: Int, dayOfWeek: Int): List<RecurringTransactionEntity> =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val lastDayOfMonth = Calendar.getInstance()
                .apply { timeInMillis = now }
                .getActualMaximum(Calendar.DAY_OF_MONTH)
            recurringDao.getActiveDue(dayOfMonth, dayOfWeek, lastDayOfMonth, now)
                .map { template ->
                    versionDao.getAt(template.id, now)?.asRecurring(template) ?: template
                }
        }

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
                    val inserted = transactionDao.insertIfAbsent(
                        TransactionEntity.create(
                            type = effective.type,
                            amount = effective.amount,
                            category = effective.category,
                            description = RecurringDescription.generated(effective.name),
                            recurringTransactionId = entity.id,
                            recurringPeriodKey = periodKey
                        )
                    )
                    if (inserted == -1L) {
                        false
                    } else {
                        recurringDao.markProcessed(entity.id, periodKey, processedAt)
                        true
                    }
                }
            }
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
                    val inserted = transactionDao.insertIfAbsent(
                        TransactionEntity.create(
                            type = effective.type,
                            amount = effective.amount,
                            category = effective.category,
                            description = RecurringDescription.generated(effective.name),
                            recurringTransactionId = entity.id,
                            recurringPeriodKey = periodKey
                        )
                    )
                    if (inserted == -1L) {
                        false
                    } else {
                        recurringDao.markProcessed(entity.id, periodKey, timestamp)
                        true
                    }
                }
            }
            processed
        }

    override suspend fun materializeProjection(
        recurringId: String,
        timestamp: Long
    ): Boolean = withContext(Dispatchers.IO) {
        val calendar = java.util.Calendar.getInstance().apply { timeInMillis = timestamp }
        val processed = database.withTransaction {
            val entity = recurringDao.getById(recurringId) ?: return@withTransaction false
            val effective = versionDao.getAt(entity.id, timestamp)
                ?.asRecurring(entity) ?: entity
            val periodKey = RecurringPeriodKey.forTimestamp(effective.frequency, calendar)
            if (!entity.active || entity.lastProcessedPeriodKey == periodKey) {
                false
            } else if (exclusionDao.exists(entity.id, periodKey) > 0 ||
                transactionDao.existsForRecurringPeriod(entity.id, periodKey) > 0
            ) {
                false
            } else {
                val inserted = transactionDao.insertIfAbsent(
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
                if (inserted == -1L) {
                    false
                } else {
                    recurringDao.markProcessed(entity.id, periodKey, System.currentTimeMillis())
                    true
                }
            }
        }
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
            Unit
        }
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
    }

    override suspend fun updateTransactionAndVersion(
        transaction: TransactionEntity,
        version: RecurringTransactionVersionEntity
    ) = withContext(Dispatchers.IO) {
        database.withTransaction {
            transactionDao.update(transaction)
            versionDao.insert(version)
        }
    }

    override suspend fun updateVersion(version: RecurringTransactionVersionEntity) =
        withContext(Dispatchers.IO) {
            versionDao.insert(version)
        }

    override suspend fun updateTransactionAndDeactivateTemplate(
        transaction: TransactionEntity,
        recurringId: String
    ) = withContext(Dispatchers.IO) {
        database.withTransaction {
            transactionDao.update(transaction)
            recurringDao.setActive(recurringId, false)
        }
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
        versions: List<RecurringTransactionVersionEntity>,
        now: Long
    ): List<RecurringTransactionEntity> {
        val currentVersions = versions
            .asSequence()
            .filter { it.effectiveAt <= now }
            .groupBy { it.recurringId }
            .mapValues { (_, list) -> list.maxByOrNull { it.effectiveAt } }
        return templates.map { template ->
            currentVersions[template.id]
                ?.asRecurring(template)
                ?: template
        }
    }
}
