package br.com.comercio.data.local.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import br.com.comercio.data.local.database.dao.RecurringTransactionDao
import br.com.comercio.data.local.database.dao.TransactionDao
import br.com.comercio.data.local.database.dao.TransactionReportDao
import br.com.comercio.data.local.security.KeyManager
import br.com.comercio.data.model.RecurringTransactionEntity
import br.com.comercio.data.model.TransactionEntity
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Database(
    entities = [TransactionEntity::class, RecurringTransactionEntity::class],
    version = 2,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun transactionDao(): TransactionDao

    abstract fun transactionReportDao(): TransactionReportDao

    abstract fun recurringTransactionDao(): RecurringTransactionDao

    companion object {
        private const val DB_NAME = "comercio.db"

        @Volatile
        private var instance: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `recurring_transactions` (" +
                        "`id` TEXT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`amount` TEXT NOT NULL, " +
                        "`dueDay` INTEGER NOT NULL, " +
                        "`dueMonth` INTEGER, " +
                        "`category` TEXT NOT NULL, " +
                        "`type` TEXT NOT NULL, " +
                        "`frequency` TEXT NOT NULL, " +
                        "`active` INTEGER NOT NULL DEFAULT 1, " +
                        "`lastProcessedPeriodKey` TEXT, " +
                        "`lastProcessedAt` INTEGER, " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_recurring_transactions_active` " +
                    "ON `recurring_transactions` (`active`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_recurring_transactions_active_dueDay` " +
                    "ON `recurring_transactions` (`active`, `dueDay`)"
                )
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `recurringTransactionId` TEXT")
            }
        }

        fun getInstance(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: build(context).also { instance = it }
            }

        private fun build(context: Context): AppDatabase {
            System.loadLibrary("sqlcipher")
            val passphrase = KeyManager.getOrCreateDatabasePassphrase(context)
            val cipherFactory = SupportOpenHelperFactory(passphrase)
            return Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                DB_NAME
            )
                .openHelperFactory(cipherFactory)
                .addMigrations(MIGRATION_1_2)
                .build()
        }
    }
}
