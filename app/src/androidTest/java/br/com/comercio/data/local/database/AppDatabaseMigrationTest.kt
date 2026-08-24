package br.com.comercio.data.local.database

import android.content.Context
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppDatabaseMigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java
    )

    @Test
    @Throws(IOException::class)
    fun migrate3To4PreservesAmountsAndBackfillsRecurringPeriod() {
        val database = helper.createDatabase(TEST_DB_NAME, 3)
        insertLegacyData(database)
        database.close()

        val migrated = helper.runMigrationsAndValidate(
            TEST_DB_NAME,
            4,
            true,
            AppDatabase.MIGRATION_3_4
        )

        migrated.query(
            "SELECT amount, recurringPeriodKey FROM transactions WHERE id = 'transaction-1'"
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(2800L, cursor.getLong(0))
            assertEquals("2024-01", cursor.getString(1))
        }
        migrated.query(
            "SELECT amount FROM recurring_transactions WHERE id = 'recurring-1'"
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(3990L, cursor.getLong(0))
        }
        migrated.close()
    }

    @Test
    @Throws(IOException::class)
    fun migrate4To5CreatesInitialRecurringVersion() {
        val database = helper.createDatabase(TEST_DB_NAME_V4, 4)
        database.execSQL(
            "INSERT INTO recurring_transactions " +
                "(id, name, amount, dueDay, dueMonth, category, type, frequency, active, " +
                "lastProcessedPeriodKey, lastProcessedAt, createdAt) VALUES " +
                "('recurring-4', 'Salario', 81100, 5, NULL, 'Salario', 'INCOME', 'MONTHLY', " +
                "1, NULL, NULL, 1735776000000)"
        )
        database.close()

        val migrated = helper.runMigrationsAndValidate(
            TEST_DB_NAME_V4,
            5,
            true,
            AppDatabase.MIGRATION_4_5
        )

        migrated.query(
            "SELECT name, amount, effectiveAt FROM recurring_transaction_versions " +
                "WHERE recurringId = 'recurring-4'"
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Salario", cursor.getString(0))
            assertEquals(81100L, cursor.getLong(1))
            assertEquals(1735776000000L, cursor.getLong(2))
        }
        migrated.close()
    }

    @Test
    @Throws(IOException::class)
    fun migrate5To6ReplacesRedundantIndices() {
        val database = helper.createDatabase(TEST_DB_NAME_V5, 5)
        database.close()

        val migrated = helper.runMigrationsAndValidate(
            TEST_DB_NAME_V5,
            6,
            true,
            AppDatabase.MIGRATION_5_6
        )

        val transactionIndices = indexNames(migrated, "transactions")
        assertTrue("index_transactions_timestamp" in transactionIndices)
        assertTrue("index_transactions_type_timestamp" in transactionIndices)
        assertTrue("index_transactions_type" !in transactionIndices)
        assertTrue("index_transactions_timestamp_type" !in transactionIndices)

        val recurringIndices = indexNames(migrated, "recurring_transactions")
        assertTrue("index_recurring_transactions_active" !in recurringIndices)
        assertTrue("index_recurring_transactions_active_dueDay" in recurringIndices)

        val versionIndices = indexNames(migrated, "recurring_transaction_versions")
        assertTrue(
            "index_recurring_transaction_versions_recurringId_effectiveAt" !in versionIndices
        )
        migrated.close()
    }

    private fun indexNames(database: SupportSQLiteDatabase, table: String): Set<String> =
        database.query("PRAGMA index_list(`$table`)").use { cursor ->
            buildSet {
                while (cursor.moveToNext()) add(cursor.getString(1))
            }
        }

    private fun insertLegacyData(database: SupportSQLiteDatabase) {
        database.execSQL(
            "INSERT INTO transactions " +
                "(id, type, amount, category, timestamp, description, recurringTransactionId) " +
                "VALUES ('transaction-1', 'EXPENSE', '28.00', 'Despesas', " +
                "1705320000000, 'Conta', 'recurring-1')"
        )
        database.execSQL(
            "INSERT INTO recurring_transactions " +
                "(id, name, amount, dueDay, dueMonth, category, type, frequency, active, " +
                "lastProcessedPeriodKey, lastProcessedAt, createdAt) " +
                "VALUES ('recurring-1', 'Conta', '39.90', 15, NULL, 'Despesas', 'EXPENSE', " +
                "'MONTHLY', 1, NULL, NULL, 1705320000000)"
        )
    }

    companion object {
        private const val TEST_DB_NAME = "migration-test.db"
        private const val TEST_DB_NAME_V4 = "migration-test-v4.db"
        private const val TEST_DB_NAME_V5 = "migration-test-v5.db"
    }
}
