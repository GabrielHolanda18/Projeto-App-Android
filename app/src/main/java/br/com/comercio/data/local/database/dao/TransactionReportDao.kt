package br.com.comercio.data.local.database.dao

import androidx.room.Dao
import androidx.room.Query
import java.math.BigDecimal
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionReportDao {

    @Query(
        """
        SELECT
            strftime('%Y-%m-%d', timestamp / 1000, 'unixepoch', 'localtime') AS periodKey,
            COALESCE(SUM(CASE WHEN type = 'INCOME' THEN amount ELSE 0 END), 0) AS totalIncome,
            COALESCE(SUM(CASE WHEN type = 'EXPENSE' THEN amount ELSE 0 END), 0) AS totalExpense,
            COALESCE(SUM(CASE WHEN type = 'INCOME' THEN amount ELSE -amount END), 0) AS net
        FROM transactions
        WHERE timestamp >= :startInclusive AND timestamp < :endExclusive
        GROUP BY periodKey
        ORDER BY periodKey ASC
        """
    )
    fun observeSumByDay(startInclusive: Long, endExclusive: Long): Flow<List<PeriodSummary>>

    @Query(
        """
        SELECT
            strftime('%G-%V', timestamp / 1000, 'unixepoch', 'localtime') AS periodKey,
            COALESCE(SUM(CASE WHEN type = 'INCOME' THEN amount ELSE 0 END), 0) AS totalIncome,
            COALESCE(SUM(CASE WHEN type = 'EXPENSE' THEN amount ELSE 0 END), 0) AS totalExpense,
            COALESCE(SUM(CASE WHEN type = 'INCOME' THEN amount ELSE -amount END), 0) AS net
        FROM transactions
        WHERE timestamp >= :startInclusive AND timestamp < :endExclusive
        GROUP BY periodKey
        ORDER BY periodKey ASC
        """
    )
    fun observeSumByWeek(startInclusive: Long, endExclusive: Long): Flow<List<PeriodSummary>>

    @Query(
        """
        SELECT
            strftime('%Y-%m', timestamp / 1000, 'unixepoch', 'localtime') AS periodKey,
            COALESCE(SUM(CASE WHEN type = 'INCOME' THEN amount ELSE 0 END), 0) AS totalIncome,
            COALESCE(SUM(CASE WHEN type = 'EXPENSE' THEN amount ELSE 0 END), 0) AS totalExpense,
            COALESCE(SUM(CASE WHEN type = 'INCOME' THEN amount ELSE -amount END), 0) AS net
        FROM transactions
        WHERE timestamp >= :startInclusive AND timestamp < :endExclusive
        GROUP BY periodKey
        ORDER BY periodKey ASC
        """
    )
    fun observeSumByMonth(startInclusive: Long, endExclusive: Long): Flow<List<PeriodSummary>>

    @Query(
        """
        SELECT
            strftime('%Y-%m', timestamp / 1000, 'unixepoch', 'localtime') AS periodKey,
            COALESCE(SUM(amount), 0) AS total
        FROM transactions
        WHERE type = 'EXPENSE'
          AND timestamp >= :startInclusive
          AND timestamp < :endExclusive
        GROUP BY periodKey
        ORDER BY periodKey ASC
        """
    )
    fun observeMonthlyExpenses(
        startInclusive: Long,
        endExclusive: Long
    ): Flow<List<MonthlyExpenseTotal>>

    @Query(
        """
        SELECT
            strftime('%Y', timestamp / 1000, 'unixepoch', 'localtime') AS periodKey,
            COALESCE(SUM(CASE WHEN type = 'INCOME' THEN amount ELSE 0 END), 0) AS totalIncome,
            COALESCE(SUM(CASE WHEN type = 'EXPENSE' THEN amount ELSE 0 END), 0) AS totalExpense,
            COALESCE(SUM(CASE WHEN type = 'INCOME' THEN amount ELSE -amount END), 0) AS net
        FROM transactions
        WHERE timestamp >= :startInclusive AND timestamp < :endExclusive
        GROUP BY periodKey
        ORDER BY periodKey ASC
        """
    )
    fun observeSumByYear(startInclusive: Long, endExclusive: Long): Flow<List<PeriodSummary>>

    @Query(
        """
        SELECT
            COALESCE(SUM(CASE WHEN type = 'INCOME' THEN amount ELSE 0 END), 0) AS totalIncome,
            COALESCE(SUM(CASE WHEN type = 'EXPENSE' THEN amount ELSE 0 END), 0) AS totalExpense,
            COALESCE(SUM(CASE WHEN type = 'INCOME' THEN amount ELSE -amount END), 0) AS net
        FROM transactions
        WHERE timestamp >= :startInclusive AND timestamp < :endExclusive
        """
    )
    fun observeTotalsBetween(startInclusive: Long, endExclusive: Long): Flow<PeriodTotals>

    @Query(
        """
        SELECT
            COALESCE(SUM(CASE WHEN type = 'INCOME' THEN amount ELSE -amount END), 0) AS net
        FROM transactions
        """
    )
    fun observeNetBalance(): Flow<BigDecimal>

    @Query(
        """
        SELECT category AS categoryKey,
               COALESCE(SUM(amount), 0) AS total
        FROM transactions
        WHERE type = 'EXPENSE' AND timestamp >= :startInclusive AND timestamp < :endExclusive
        GROUP BY category COLLATE NOCASE
        ORDER BY SUM(amount) DESC
        LIMIT 5
        """
    )
    fun observeTopExpensesByCategory(
        startInclusive: Long,
        endExclusive: Long
    ): Flow<List<CategoryTotal>>
}
