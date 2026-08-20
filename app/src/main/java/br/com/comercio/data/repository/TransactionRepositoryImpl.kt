package br.com.comercio.data.repository

import br.com.comercio.data.local.database.dao.CategoryTotal
import br.com.comercio.data.local.database.dao.PeriodSummary
import br.com.comercio.data.local.database.dao.PeriodTotals
import br.com.comercio.data.local.database.dao.TransactionDao
import br.com.comercio.data.local.database.dao.TransactionReportDao
import br.com.comercio.data.model.TransactionEntity
import br.com.comercio.data.model.TransactionType
import br.com.comercio.domain.repository.TransactionRepository
import java.math.BigDecimal
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow

@OptIn(ExperimentalCoroutinesApi::class)
class TransactionRepositoryImpl(
    private val transactionDao: TransactionDao,
    private val transactionReportDao: TransactionReportDao
) : TransactionRepository {

    override fun observeAll(): Flow<List<TransactionEntity>> = transactionDao.observeAll()

    override fun observeByType(type: TransactionType): Flow<List<TransactionEntity>> =
        transactionDao.observeByType(type)

    override fun observeBetween(start: Long, end: Long): Flow<List<TransactionEntity>> =
        transactionDao.observeBetween(start, end)

    override fun observeSummaryDay(start: Long, end: Long): Flow<List<PeriodSummary>> =
        transactionDao.observeAll().flatMapLatest {
            flow { emit(transactionReportDao.sumByDay(start, end)) }
        }

    override fun observeSummaryWeek(start: Long, end: Long): Flow<List<PeriodSummary>> =
        transactionDao.observeAll().flatMapLatest {
            flow { emit(transactionReportDao.sumByWeek(start, end)) }
        }

    override fun observeSummaryMonth(start: Long, end: Long): Flow<List<PeriodSummary>> =
        transactionDao.observeAll().flatMapLatest {
            flow { emit(transactionReportDao.sumByMonth(start, end)) }
        }

    override fun observeSummaryYear(start: Long, end: Long): Flow<List<PeriodSummary>> =
        transactionDao.observeAll().flatMapLatest {
            flow { emit(transactionReportDao.sumByYear(start, end)) }
        }

    override fun observeTotals(start: Long, end: Long): Flow<PeriodTotals> =
        transactionDao.observeAll().flatMapLatest {
            flow { emit(transactionReportDao.totalsBetween(start, end)) }
        }

    override fun observeNetBalance(): Flow<BigDecimal> =
        transactionDao.observeAll().flatMapLatest {
            flow { emit(transactionReportDao.netBalance()) }
        }

    override fun observeExpensesByCategory(start: Long, end: Long): Flow<List<CategoryTotal>> =
        transactionDao.observeAll().flatMapLatest {
            flow { emit(transactionReportDao.expensesByCategory(start, end)) }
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

    override suspend fun deleteById(id: String): Int = transactionDao.deleteById(id)
}