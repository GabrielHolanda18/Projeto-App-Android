package br.com.comercio.data.local.database.dao

import androidx.room.Dao
import androidx.room.Query
import java.math.BigDecimal

@Dao
interface TransactionReportDao {

    @Query(
        """
        SELECT
            strftime('%Y-%m-%d', timestamp / 1000, 'unixepoch', 'localtime') AS periodKey,
            printf('%.2f', COALESCE(SUM(CASE WHEN type = 'INCOME' THEN CAST(amount AS REAL) ELSE 0 END), 0)) AS totalIncome,
            printf('%.2f', COALESCE(SUM(CASE WHEN type = 'EXPENSE' THEN CAST(amount AS REAL) ELSE 0 END), 0)) AS totalExpense,
            printf('%.2f', COALESCE(SUM(CASE WHEN type = 'INCOME' THEN CAST(amount AS REAL) ELSE -CAST(amount AS REAL) END), 0)) AS net
        FROM transactions
        WHERE timestamp >= :startInclusive AND timestamp < :endExclusive
        GROUP BY periodKey
        ORDER BY periodKey ASC
        """
    )
    suspend fun sumByDay(startInclusive: Long, endExclusive: Long): List<PeriodSummary>

    @Query(
        """
        SELECT
            strftime('%G-%V', timestamp / 1000, 'unixepoch', 'localtime') AS periodKey,
            printf('%.2f', COALESCE(SUM(CASE WHEN type = 'INCOME' THEN CAST(amount AS REAL) ELSE 0 END), 0)) AS totalIncome,
            printf('%.2f', COALESCE(SUM(CASE WHEN type = 'EXPENSE' THEN CAST(amount AS REAL) ELSE 0 END), 0)) AS totalExpense,
            printf('%.2f', COALESCE(SUM(CASE WHEN type = 'INCOME' THEN CAST(amount AS REAL) ELSE -CAST(amount AS REAL) END), 0)) AS net
        FROM transactions
        WHERE timestamp >= :startInclusive AND timestamp < :endExclusive
        GROUP BY periodKey
        ORDER BY periodKey ASC
        """
    )
    suspend fun sumByWeek(startInclusive: Long, endExclusive: Long): List<PeriodSummary>

    @Query(
        """
        SELECT
            strftime('%Y-%m', timestamp / 1000, 'unixepoch', 'localtime') AS periodKey,
            printf('%.2f', COALESCE(SUM(CASE WHEN type = 'INCOME' THEN CAST(amount AS REAL) ELSE 0 END), 0)) AS totalIncome,
            printf('%.2f', COALESCE(SUM(CASE WHEN type = 'EXPENSE' THEN CAST(amount AS REAL) ELSE 0 END), 0)) AS totalExpense,
            printf('%.2f', COALESCE(SUM(CASE WHEN type = 'INCOME' THEN CAST(amount AS REAL) ELSE -CAST(amount AS REAL) END), 0)) AS net
        FROM transactions
        WHERE timestamp >= :startInclusive AND timestamp < :endExclusive
        GROUP BY periodKey
        ORDER BY periodKey ASC
        """
    )
    suspend fun sumByMonth(startInclusive: Long, endExclusive: Long): List<PeriodSummary>

    @Query(
        """
        SELECT
            strftime('%Y', timestamp / 1000, 'unixepoch', 'localtime') AS periodKey,
            printf('%.2f', COALESCE(SUM(CASE WHEN type = 'INCOME' THEN CAST(amount AS REAL) ELSE 0 END), 0)) AS totalIncome,
            printf('%.2f', COALESCE(SUM(CASE WHEN type = 'EXPENSE' THEN CAST(amount AS REAL) ELSE 0 END), 0)) AS totalExpense,
            printf('%.2f', COALESCE(SUM(CASE WHEN type = 'INCOME' THEN CAST(amount AS REAL) ELSE -CAST(amount AS REAL) END), 0)) AS net
        FROM transactions
        WHERE timestamp >= :startInclusive AND timestamp < :endExclusive
        GROUP BY periodKey
        ORDER BY periodKey ASC
        """
    )
    suspend fun sumByYear(startInclusive: Long, endExclusive: Long): List<PeriodSummary>

    @Query(
        """
        SELECT
            printf('%.2f', COALESCE(SUM(CASE WHEN type = 'INCOME' THEN CAST(amount AS REAL) ELSE 0 END), 0)) AS totalIncome,
            printf('%.2f', COALESCE(SUM(CASE WHEN type = 'EXPENSE' THEN CAST(amount AS REAL) ELSE 0 END), 0)) AS totalExpense,
            printf('%.2f', COALESCE(SUM(CASE WHEN type = 'INCOME' THEN CAST(amount AS REAL) ELSE -CAST(amount AS REAL) END), 0)) AS net
        FROM transactions
        WHERE timestamp >= :startInclusive AND timestamp < :endExclusive
        """
    )
    suspend fun totalsBetween(startInclusive: Long, endExclusive: Long): PeriodTotals

    @Query(
        """
        SELECT
            printf('%.2f', COALESCE(SUM(CASE WHEN type = 'INCOME' THEN CAST(amount AS REAL) ELSE -CAST(amount AS REAL) END), 0)) AS net
        FROM transactions
        """
    )
    suspend fun netBalance(): BigDecimal

    @Query(
        """
        SELECT category AS categoryKey,
               printf('%.2f', COALESCE(SUM(CAST(amount AS REAL)), 0)) AS total
        FROM transactions
        WHERE type = 'EXPENSE' AND timestamp >= :startInclusive AND timestamp < :endExclusive
        GROUP BY category COLLATE NOCASE
        ORDER BY SUM(CAST(amount AS REAL)) DESC
        """
    )
    suspend fun expensesByCategory(startInclusive: Long, endExclusive: Long): List<CategoryTotal>
}