package br.com.comercio.data.repository

import br.com.comercio.data.local.database.dao.CategoryTotal
import br.com.comercio.data.local.database.dao.MonthlyExpenseTotal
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
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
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
    override fun observeAll(): Flow<List<TransactionEntity>> =
        transactionDao.observeAll().distinctUntilChanged()

    override fun observeLatest(limit: Int): Flow<List<TransactionEntity>> {
        require(limit > 0) { "limit deve ser positivo" }
        return transactionDao.observeLatest(limit).distinctUntilChanged()
    }

    override fun observeRecent(limit: Int): Flow<List<TransactionEntity>> {
        require(limit > 0) { "limit deve ser positivo" }
        return transactionDao.observeRecent(limit).distinctUntilChanged()
    }

    override fun observeByType(type: TransactionType): Flow<List<TransactionEntity>> =
        transactionDao.observeByType(type).distinctUntilChanged()

    override fun observeBetween(start: Long, end: Long): Flow<List<TransactionEntity>> =
        transactionDao.observeBetween(start, end).distinctUntilChanged()

    override fun observeSummaryDay(start: Long, end: Long): Flow<List<PeriodSummary>> =
        transactionReportDao.observeSumByDay(start, end).distinctUntilChanged()

    override fun observeSummaryWeek(start: Long, end: Long): Flow<List<PeriodSummary>> =
        transactionReportDao.observeSumByWeek(start, end).distinctUntilChanged()

    override fun observeSummaryMonth(start: Long, end: Long): Flow<List<PeriodSummary>> =
        transactionReportDao.observeSumByMonth(start, end).distinctUntilChanged()

    override fun observeMonthlyExpenses(
        start: Long,
        end: Long
    ): Flow<List<MonthlyExpenseTotal>> =
        transactionReportDao.observeMonthlyExpenses(start, end).distinctUntilChanged()

    override fun observeSummaryYear(start: Long, end: Long): Flow<List<PeriodSummary>> =
        transactionReportDao.observeSumByYear(start, end).distinctUntilChanged()

    override fun observeTotals(start: Long, end: Long): Flow<PeriodTotals> =
        transactionReportDao.observeTotalsBetween(start, end).distinctUntilChanged()

    override fun observeNetBalance(): Flow<BigDecimal> =
        transactionReportDao.observeNetBalance().distinctUntilChanged()

    override fun observeExpensesByCategory(start: Long, end: Long): Flow<List<CategoryTotal>> =
        transactionReportDao.observeTopExpensesByCategory(start, end).distinctUntilChanged()

    override fun observeMonthRows(start: Long, end: Long): Flow<List<TransactionListItem>> {
        if (end == Long.MAX_VALUE) {
            return transactionDao.observeBetween(start, end)
                .map { transactions ->
                    transactions.map { TransactionListItem(it, isProjected = false) }
                }
                .distinctUntilChanged()
        }

        return recurringDao.observeActive()
            .flatMapLatest { recurring ->
                val recurringIds = recurring.map { it.id }
                combine(
                    transactionDao.observeBetween(start, end),
                    recurringExclusionDao.observeForRecurringIds(recurringIds),
                    recurringVersionDao.observeRelevant(recurringIds, start, end)
                ) { realTransactions, exclusions, versions ->
                    val versionsByRecurringId = versions.groupBy { it.recurringId }
                    val today = Calendar.getInstance()
                    val excluded = exclusions.mapTo(mutableSetOf()) {
                        "${it.recurringId}|${it.periodKey}"
                    }
                    val realRows = realTransactions.map {
                        TransactionListItem(it, isProjected = false)
                    }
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
                        ).map { projected ->
                            TransactionListItem(projected, isProjected = true, rec.id)
                        }
                    }
                    (realRows + projectedRows).sortedByDescending { it.transaction.timestamp }
                }
            }
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)
    }

    override suspend fun getById(id: String): TransactionEntity? = transactionDao.getById(id)

    override suspend fun insert(transaction: TransactionEntity): Long =
        transactionDao.insert(transaction)

    override suspend fun insertAll(transactions: List<TransactionEntity>) =
        transactionDao.applyBatch(transactions)

    override suspend fun update(transaction: TransactionEntity) =
        transactionDao.update(transaction)

    override suspend fun delete(transaction: TransactionEntity) =
        transactionDao.delete(transaction)

    override fun observeCategories(): Flow<List<String>> =
        transactionDao.observeCategories().distinctUntilChanged()

    override suspend fun deleteById(id: String): Int =
        transactionDao.deleteById(id)
}
