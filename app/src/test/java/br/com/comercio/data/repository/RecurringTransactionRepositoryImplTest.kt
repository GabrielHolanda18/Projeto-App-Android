package br.com.comercio.data.repository

import androidx.room.withTransaction
import br.com.comercio.data.local.database.AppDatabase
import br.com.comercio.data.local.database.dao.RecurringExclusionDao
import br.com.comercio.data.local.database.dao.RecurringTransactionDao
import br.com.comercio.data.local.database.dao.RecurringTransactionVersionDao
import br.com.comercio.data.local.database.dao.TransactionDao
import br.com.comercio.data.model.RecurringFrequency
import br.com.comercio.data.model.RecurringTransactionEntity
import br.com.comercio.data.model.RecurringTransactionVersionEntity
import br.com.comercio.data.model.TransactionEntity
import br.com.comercio.data.model.TransactionType
import br.com.comercio.domain.recurring.RecurringPeriodKey
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.slot
import io.mockk.unmockkStatic
import java.math.BigDecimal
import java.util.Calendar
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecurringTransactionRepositoryImplTest {

    @After
    fun tearDown() {
        unmockkStatic("androidx.room.RoomDatabaseKt")
    }

    @Test
    fun observeAllEvaluatesEffectiveVersionAgainstFreshTimestamp() = runTest {
        val template = sampleTemplate(RecurringFrequency.MONTHLY, dueDay = 10)
        val initialVersion = RecurringTransactionVersionEntity.from(template, template.createdAt - 10_000L)
        val soonEffective = System.currentTimeMillis() + 50L
        val futureVersion = RecurringTransactionVersionEntity.from(
            template.copy(amount = BigDecimal("199.00")),
            soonEffective
        )
        val templatesFlow = MutableStateFlow(listOf(template))
        val versionsFlow = MutableStateFlow(listOf(initialVersion, futureVersion))

        val recurringDao = mockk<RecurringTransactionDao> {
            every { observeAll() } returns templatesFlow
        }
        val versionDao = mockk<RecurringTransactionVersionDao> {
            every { observeAll() } returns versionsFlow
        }
        val repository = RecurringTransactionRepositoryImpl(
            recurringDao = recurringDao,
            versionDao = versionDao,
            transactionDao = mockk(),
            exclusionDao = mockk(),
            database = mockk()
        )

        val flow = repository.observeAll()
        assertEquals(BigDecimal("100.00"), flow.first().single().amount)

        Thread.sleep(100L)
        versionsFlow.value = listOf(initialVersion, futureVersion.copy())
        assertEquals(BigDecimal("199.00"), flow.first().single().amount)
    }

    @Test
    fun getActiveDueReturnsEffectiveVersionAndPassesLastDayOfMonth() = runTest {
        val template = sampleTemplate(RecurringFrequency.MONTHLY, dueDay = 10)
        val effective = template.copy(frequency = RecurringFrequency.MONTHLY, dueDay = 31, amount = BigDecimal("150.00"))
        val version = RecurringTransactionVersionEntity.from(effective, template.createdAt)
        val expectedLastDay = Calendar.getInstance().getActualMaximum(Calendar.DAY_OF_MONTH)

        val recurringDao = mockk<RecurringTransactionDao> {
            coEvery { getActiveDue(any(), any(), expectedLastDay, any()) } returns listOf(template)
        }
        val versionDao = mockk<RecurringTransactionVersionDao> {
            coEvery { getAt(template.id, any()) } returns version
        }
        val repository = RecurringTransactionRepositoryImpl(
            recurringDao = recurringDao,
            versionDao = versionDao,
            transactionDao = mockk(),
            exclusionDao = mockk(),
            database = mockk()
        )

        val result = repository.getActiveDue(dayOfMonth = 28, dayOfWeek = Calendar.SATURDAY)
        assertEquals(1, result.size)
        assertEquals(31, result.single().dueDay)
        assertEquals(BigDecimal("150.00"), result.single().amount)
    }

    @Test
    fun materializeProjectionUsesEffectiveVersionFrequencyForPeriodKey() = runTest {
        mockkStatic("androidx.room.RoomDatabaseKt")
        val database = mockk<AppDatabase>()
        coEvery { database.withTransaction<Any?>(any()) } coAnswers {
            val block = secondArg<suspend () -> Any?>()
            block()
        }
        val template = sampleTemplate(RecurringFrequency.MONTHLY, dueDay = 10)
        val weeklyVersion = RecurringTransactionVersionEntity.from(
            template.copy(frequency = RecurringFrequency.WEEKLY, dueDay = Calendar.MONDAY),
            template.createdAt
        )
        val timestamp = Calendar.getInstance().apply {
            clear()
            set(2026, Calendar.AUGUST, 17, 12, 0, 0)
        }.timeInMillis
        val expectedKey = RecurringPeriodKey.forTimestamp(
            RecurringFrequency.WEEKLY,
            Calendar.getInstance().apply { timeInMillis = timestamp }
        )

        val recurringDao = mockk<RecurringTransactionDao> {
            coEvery { getById(template.id) } returns template
            coEvery { markProcessed(template.id, expectedKey, any()) } returns Unit
        }
        val versionDao = mockk<RecurringTransactionVersionDao> {
            coEvery { getAt(template.id, timestamp) } returns weeklyVersion
        }
        val exclusionDao = mockk<RecurringExclusionDao> {
            coEvery { exists(template.id, expectedKey) } returns 0
        }
        val insertedTx = slot<TransactionEntity>()
        val transactionDao = mockk<TransactionDao> {
            coEvery { existsForRecurringPeriod(template.id, expectedKey) } returns 0
            coEvery { insertIfAbsent(capture(insertedTx)) } returns 1L
        }
        val repository = RecurringTransactionRepositoryImpl(
            recurringDao = recurringDao,
            versionDao = versionDao,
            transactionDao = transactionDao,
            exclusionDao = exclusionDao,
            database = database
        )

        assertTrue(repository.materializeProjection(template.id, timestamp))
        assertEquals(expectedKey, insertedTx.captured.recurringPeriodKey)
        coVerify(exactly = 1) { recurringDao.markProcessed(template.id, expectedKey, any()) }
    }

    private fun sampleTemplate(frequency: RecurringFrequency, dueDay: Int) =
        RecurringTransactionEntity.create(
            name = "Plano",
            amount = BigDecimal("100.00"),
            dueDay = dueDay,
            category = "Servicos",
            type = TransactionType.EXPENSE,
            frequency = frequency
        )
}
