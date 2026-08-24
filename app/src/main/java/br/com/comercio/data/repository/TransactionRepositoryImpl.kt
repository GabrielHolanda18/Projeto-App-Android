package br.com.comercio.data.repository

import br.com.comercio.data.local.database.dao.CategoryTotal
import br.com.comercio.data.local.database.dao.PeriodSummary
import br.com.comercio.data.local.database.dao.PeriodTotals
import br.com.comercio.data.local.database.dao.RecurringExclusionDao
import br.com.comercio.data.local.database.dao.RecurringTransactionDao
import br.com.comercio.data.local.database.dao.RecurringTransactionVersionDao
import br.com.comercio.data.local.database.dao.TransactionDao
import br.com.comercio.data.local.database.dao.TransactionReportDao
import br.com.comercio.data.model.TransactionEntity
import br.com.comercio.data.model.TransactionType
import br.com.comercio.domain.model.TransactionListItem
import br.com.comercio.domain.recurring.RecurringMaterializedPeriods
import br.com.comercio.domain.recurring.RecurringProjection
import br.com.comercio.domain.repository.TransactionRepository
import java.math.BigDecimal
import java.util.Calendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

@OptIn(ExperimentalCoroutinesApi::class)
class TransactionRepositoryImpl(
    private val transactionDao: TransactionDao,
    private val transactionReportDao: TransactionReportDao,
    private val recurringDao: RecurringTransactionDao,
    private val recurringVersionDao: RecurringTransactionVersionDao,
    private val recurringExclusionDao: RecurringExclusionDao
) : TransactionRepository {

    private val invalidation = TransactionInvalidation.flow

    override fun observeAll(): Flow<List<TransactionEntity>> = transactionDao.observeAll()

    override fun observeByType(type: TransactionType): Flow<List<TransactionEntity>> =
        transactionDao.observeByType(type)

    override fun observeBetween(start: Long, end: Long): Flow<List<TransactionEntity>> =
        transactionDao.observeBetween(start, end)

    override fun observeSummaryDay(start: Long, end: Long): Flow<List<PeriodSummary>> =
        invalidation.flatMapLatest {
            flow { emit(transactionReportDao.sumByDay(start, end)) }
        }.flowOn(Dispatchers.Default)

    override fun observeSummaryWeek(start: Long, end: Long): Flow<List<PeriodSummary>> =
        invalidation.flatMapLatest {
            flow { emit(transactionReportDao.sumByWeek(start, end)) }
        }.flowOn(Dispatchers.Default)

    override fun observeSummaryMonth(start: Long, end: Long): Flow<List<PeriodSummary>> =
        invalidation.flatMapLatest {
            flow { emit(transactionReportDao.sumByMonth(start, end)) }
        }.flowOn(Dispatchers.Default)

    override fun observeSummaryYear(start: Long, end: Long): Flow<List<PeriodSummary>> =
        invalidation.flatMapLatest {
            flow { emit(transactionReportDao.sumByYear(start, end)) }
        }.flowOn(Dispatchers.Default)

    override fun observeTotals(start: Long, end: Long): Flow<PeriodTotals> =
        invalidation.flatMapLatest {
            flow { emit(transactionReportDao.totalsBetween(start, end)) }
        }.flowOn(Dispatchers.Default)

    override fun observeNetBalance(): Flow<BigDecimal> =
        invalidation.flatMapLatest {
            flow { emit(transactionReportDao.netBalance()) }
        }.flowOn(Dispatchers.Default)

    override fun observeExpensesByCategory(start: Long, end: Long): Flow<List<CategoryTotal>> =
        invalidation.flatMapLatest {
            flow { emit(transactionReportDao.expensesByCategory(start, end)) }
        }.flowOn(Dispatchers.Default)

    override fun observeMonthRows(start: Long, end: Long): Flow<List<TransactionListItem>> =
        combine(
            transactionDao.observeBetween(start, end),
            recurringDao.observeActive(),
            recurringExclusionDao.observeAll(),
            recurringVersionDao.observeAll()
        ) { realTransactions, recurring, exclusions, versions ->
            val versionsByRecurringId = versions.groupBy { it.recurringId }
            val today = Calendar.getInstance()
            val excluded = exclusions.mapTo(mutableSetOf()) {
                "${it.recurringId}|${it.periodKey}"
            }
            val realRows = realTransactions.map { TransactionListItem(it, isProjected = false) }
            val materializedPeriodKeys = RecurringMaterializedPeriods.from(
                transactions = realTransactions,
                recurringTransactions = recurring
            )
            val projectedRows = recurring.flatMap { rec ->
                RecurringProjection.project(
                    recurring = rec,
                    versions = versionsByRecurringId[rec.id].orEmpty(),
                    start = start,
                    end = end,
                    today = today,
                    excludedPeriodKeys = excluded,
                    materializedPeriodKeys = materializedPeriodKeys
                )
                    .map { projected -> TransactionListItem(projected, isProjected = true, rec.id) }
            }
            (realRows + projectedRows).sortedByDescending { it.transaction.timestamp }
        }.flowOn(Dispatchers.Default)

    override suspend fun getById(id: String): TransactionEntity? = transactionDao.getById(id)

    override suspend fun insert(transaction: TransactionEntity): Long =
        transactionDao.insert(transaction).also { TransactionInvalidation.signal() }

    override suspend fun insertAll(transactions: List<TransactionEntity>) =
        transactionDao.applyBatch(transactions).also { TransactionInvalidation.signal() }

    override suspend fun update(transaction: TransactionEntity) =
        transactionDao.update(transaction).also { TransactionInvalidation.signal() }

    override suspend fun delete(transaction: TransactionEntity) =
        transactionDao.delete(transaction).also { TransactionInvalidation.signal() }

    override fun observeCategories(): Flow<List<String>> = transactionDao.observeCategories()

    override suspend fun deleteById(id: String): Int =
        transactionDao.deleteById(id).also { TransactionInvalidation.signal() }
}
