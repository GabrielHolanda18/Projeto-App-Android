package br.com.comercio.data.repository

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import br.com.comercio.data.local.database.AppDatabase
import br.com.comercio.data.model.RecurringFrequency
import br.com.comercio.data.model.RecurringTransactionEntity
import br.com.comercio.data.model.TransactionType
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
}
