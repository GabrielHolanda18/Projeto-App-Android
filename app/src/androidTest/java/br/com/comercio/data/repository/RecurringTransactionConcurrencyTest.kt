package br.com.comercio.data.repository

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import br.com.comercio.data.local.database.AppDatabase
import br.com.comercio.data.model.RecurringFrequency
import br.com.comercio.data.model.RecurringTransactionEntity
import br.com.comercio.data.model.RecurringTransactionVersionEntity
import br.com.comercio.data.model.TransactionType
import java.util.Calendar
import java.math.BigDecimal
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RecurringTransactionConcurrencyTest {

    private lateinit var database: AppDatabase
    private lateinit var repository: RecurringTransactionRepositoryImpl

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        repository = RecurringTransactionRepositoryImpl(
            recurringDao = database.recurringTransactionDao(),
            versionDao = database.recurringTransactionVersionDao(),
            transactionDao = database.transactionDao(),
            exclusionDao = database.recurringExclusionDao(),
            database = database
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun concurrentMaterializationCreatesOnlyOneTransaction() = runBlocking {
        val recurring = RecurringTransactionEntity.create(
            name = "Aluguel",
            amount = BigDecimal("1250.00"),
            dueDay = 10,
            category = "Moradia",
            type = TransactionType.EXPENSE,
            frequency = RecurringFrequency.MONTHLY
        )
        repository.insert(recurring)

        val results = coroutineScope {
            List(2) {
                async {
                    repository.processDue(
                        id = recurring.id,
                        periodKey = "2026-08",
                        processedAt = 1_776_067_200_000L
                    )
                }
            }.awaitAll()
        }

        assertEquals(1, results.count { it })
        assertEquals(1, database.transactionDao().count())
    }

    @Test
    fun getActiveDueRespectsEffectiveVersionDueDayClampAndFutureStart() = runBlocking {
        val feb28 = Calendar.getInstance().apply {
            clear()
            set(2026, Calendar.FEBRUARY, 28, 12, 0, 0)
        }.timeInMillis
        val jan1 = Calendar.getInstance().apply {
            clear()
            set(2026, Calendar.JANUARY, 1, 0, 0, 0)
        }.timeInMillis
        val feb1 = Calendar.getInstance().apply {
            clear()
            set(2026, Calendar.FEBRUARY, 1, 0, 0, 0)
        }.timeInMillis
        val mar1 = Calendar.getInstance().apply {
            clear()
            set(2026, Calendar.MARCH, 1, 0, 0, 0)
        }.timeInMillis

        // Template antigo com dueDay=10, versao efetiva em fev com dueDay=31 (deve vencer em 28/02).
        val versioned = RecurringTransactionEntity.create(
            name = "Aluguel",
            amount = BigDecimal("1000.00"),
            dueDay = 10,
            category = "Moradia",
            type = TransactionType.EXPENSE,
            frequency = RecurringFrequency.MONTHLY
        ).copy(createdAt = jan1)
        repository.insert(versioned)
        repository.updateVersion(
            RecurringTransactionVersionEntity.from(versioned.copy(dueDay = 31), feb1)
        )

        // Recorrencia agendada para comecar no proximo mes (nao deve vencer em 28/02).
        val futureStart = RecurringTransactionEntity.create(
            name = "Futura",
            amount = BigDecimal("50.00"),
            dueDay = 28,
            category = "Servicos",
            type = TransactionType.EXPENSE,
            frequency = RecurringFrequency.MONTHLY
        ).copy(createdAt = mar1)
        repository.insert(futureStart)

        val due = database.recurringTransactionDao().getActiveDue(
            dayOfMonth = 28,
            dayOfWeek = Calendar.SATURDAY,
            lastDayOfMonth = 28,
            now = feb28
        )
        assertEquals(listOf(versioned.id), due.map { it.id })
    }
}
