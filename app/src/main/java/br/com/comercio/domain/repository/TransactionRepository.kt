package br.com.comercio.domain.repository

import br.com.comercio.data.local.database.dao.CategoryTotal
import br.com.comercio.data.local.database.dao.MonthlyExpenseTotal
import br.com.comercio.data.local.database.dao.PeriodSummary
import br.com.comercio.data.local.database.dao.PeriodTotals
import br.com.comercio.data.model.TransactionEntity
import br.com.comercio.data.model.TransactionType
import br.com.comercio.domain.model.TransactionListItem
import java.math.BigDecimal
import kotlinx.coroutines.flow.Flow

interface TransactionRepository {

    fun observeAll(): Flow<List<TransactionEntity>>

    fun observeLatest(limit: Int): Flow<List<TransactionEntity>>

    fun observeRecent(limit: Int = 5): Flow<List<TransactionEntity>>

    fun observeByType(type: TransactionType): Flow<List<TransactionEntity>>

    fun observeBetween(start: Long, end: Long): Flow<List<TransactionEntity>>

    fun observeSummaryDay(start: Long, end: Long): Flow<List<PeriodSummary>>

    fun observeSummaryWeek(start: Long, end: Long): Flow<List<PeriodSummary>>

    fun observeSummaryMonth(start: Long, end: Long): Flow<List<PeriodSummary>>

    fun observeMonthlyExpenses(start: Long, end: Long): Flow<List<MonthlyExpenseTotal>>

    fun observeSummaryYear(start: Long, end: Long): Flow<List<PeriodSummary>>

    fun observeTotals(start: Long, end: Long): Flow<PeriodTotals>

    fun observeNetBalance(): Flow<BigDecimal>

    fun observeExpensesByCategory(start: Long, end: Long): Flow<List<CategoryTotal>>

    fun observeMonthRows(start: Long, end: Long): Flow<List<TransactionListItem>>

    suspend fun getById(id: String): TransactionEntity?

    suspend fun insert(transaction: TransactionEntity): Long

    suspend fun insertAll(transactions: List<TransactionEntity>)

    suspend fun update(transaction: TransactionEntity)

    suspend fun delete(transaction: TransactionEntity)

    suspend fun deleteById(id: String): Int

    fun observeCategories(): Flow<List<String>>
}
