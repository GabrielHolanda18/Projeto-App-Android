package br.com.comercio.data.repository

import br.com.comercio.data.local.database.dao.RecurringExclusionDao
import br.com.comercio.data.local.database.dao.RecurringTransactionDao
import br.com.comercio.data.local.database.dao.RecurringTransactionVersionDao
import br.com.comercio.data.local.database.dao.TransactionDao
import br.com.comercio.data.local.database.dao.TransactionReportDao
import br.com.comercio.data.model.RecurringFrequency
import br.com.comercio.data.model.RecurringTransactionEntity
import br.com.comercio.data.model.TransactionEntity
import br.com.comercio.data.model.TransactionType
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.math.BigDecimal
import java.util.Calendar
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class TransactionRepositoryImplTest {

    @Test
    fun unboundedHistoryDoesNotGenerateInfiniteFutureProjections() = kotlinx.coroutines.test.runTest {
        val transactionDao = mockk<TransactionDao>()
        val reportDao = mockk<TransactionReportDao>()
        val recurringDao = mockk<RecurringTransactionDao>()
        val versionDao = mockk<RecurringTransactionVersionDao>()
        val exclusionDao = mockk<RecurringExclusionDao>()
        val recurring = RecurringTransactionEntity.create(
            name = "Salário",
            amount = BigDecimal("850.00"),
            dueDay = 5,
            category = "Salário",
            type = TransactionType.INCOME,
            frequency = RecurringFrequency.MONTHLY
        )
        val realTransaction = TransactionEntity.create(
            type = TransactionType.EXPENSE,
            amount = BigDecimal("20.00"),
            category = "Mercado"
        )
        val start = 0L
        val end = Long.MAX_VALUE

        every { transactionDao.observeBetween(start, end) } returns flowOf(listOf(realTransaction))
        every { recurringDao.observeActive() } returns flowOf(listOf(recurring))
        every { exclusionDao.observeAll() } returns flowOf(emptyList())
        every { versionDao.observeAll() } returns flowOf(emptyList())

        val repository = TransactionRepositoryImpl(
            transactionDao = transactionDao,
            transactionReportDao = reportDao,
            recurringDao = recurringDao,
            recurringVersionDao = versionDao,
            recurringExclusionDao = exclusionDao
        )

        val rows = repository.observeMonthRows(start, end).first()

        assertEquals(listOf(realTransaction), rows.map { it.transaction })
        assertEquals(false, rows.any { it.isProjected })
    }

    @Test
    fun boundedHistoryReadsOnlyRelevantRecurringData() = kotlinx.coroutines.test.runTest {
        val transactionDao = mockk<TransactionDao>()
        val reportDao = mockk<TransactionReportDao>()
        val recurringDao = mockk<RecurringTransactionDao>()
        val versionDao = mockk<RecurringTransactionVersionDao>()
        val exclusionDao = mockk<RecurringExclusionDao>()
        val recurring = RecurringTransactionEntity.create(
            name = "Aluguel",
            amount = BigDecimal("1250.00"),
            dueDay = 5,
            category = "Moradia",
            type = TransactionType.EXPENSE,
            frequency = RecurringFrequency.MONTHLY
        )
        val start = calendar(2099, Calendar.JANUARY, 1).timeInMillis
        val end = calendar(2099, Calendar.FEBRUARY, 1).timeInMillis
        val recurringIds = listOf(recurring.id)

        every { recurringDao.observeActive() } returns flowOf(listOf(recurring))
        every { transactionDao.observeBetween(start, end) } returns flowOf(emptyList())
        every { exclusionDao.observeForRecurringIds(recurringIds) } returns flowOf(emptyList())
        every {
            versionDao.observeRelevant(recurringIds, start, end)
        } returns flowOf(emptyList())

        val repository = TransactionRepositoryImpl(
            transactionDao = transactionDao,
            transactionReportDao = reportDao,
            recurringDao = recurringDao,
            recurringVersionDao = versionDao,
            recurringExclusionDao = exclusionDao
        )

        val rows = repository.observeMonthRows(start, end).first()

        assertEquals(1, rows.count { it.isProjected })
        verify(exactly = 0) { exclusionDao.observeAll() }
        verify(exactly = 0) { versionDao.observeAll() }
    }

    @Test
    fun observeRecentDelegatesToDaoWithDefaultLimitFive() = kotlinx.coroutines.test.runTest {
        val transactionDao = mockk<TransactionDao>()
        val reportDao = mockk<TransactionReportDao>()
        val recurringDao = mockk<RecurringTransactionDao>()
        val versionDao = mockk<RecurringTransactionVersionDao>()
        val exclusionDao = mockk<RecurringExclusionDao>()
        val expected = listOf(
            TransactionEntity.create(
                type = TransactionType.EXPENSE,
                amount = BigDecimal("45.00"),
                category = "Mercado",
                timestamp = 5_000L
            )
        )

        every { transactionDao.observeRecent(5) } returns flowOf(expected)

        val repository = TransactionRepositoryImpl(
            transactionDao = transactionDao,
            transactionReportDao = reportDao,
            recurringDao = recurringDao,
            recurringVersionDao = versionDao,
            recurringExclusionDao = exclusionDao
        )

        val result = repository.observeRecent().first()

        assertEquals(expected, result)
        verify(exactly = 1) { transactionDao.observeRecent(5) }
    }

    @Test
    fun observeRecentRejectsNonPositiveLimit() {
        val repository = TransactionRepositoryImpl(
            transactionDao = mockk(),
            transactionReportDao = mockk(),
            recurringDao = mockk(),
            recurringVersionDao = mockk(),
            recurringExclusionDao = mockk()
        )

        assertThrows(IllegalArgumentException::class.java) {
            repository.observeRecent(0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            repository.observeRecent(-3)
        }
    }

    private fun calendar(year: Int, month: Int, day: Int): Calendar =
        Calendar.getInstance().apply {
            clear()
            set(year, month, day, 0, 0, 0)
        }
}
