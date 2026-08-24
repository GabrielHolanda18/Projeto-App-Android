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
    }
}
