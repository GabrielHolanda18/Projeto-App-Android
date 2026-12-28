package br.com.comercio.data.local.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import br.com.comercio.data.local.database.dao.CategoryBudgetDao
import br.com.comercio.data.local.database.dao.RecurringExclusionDao
import br.com.comercio.data.local.database.dao.RecurringTransactionDao
import br.com.comercio.data.local.database.dao.RecurringTransactionVersionDao
import br.com.comercio.data.local.database.dao.TransactionDao
import br.com.comercio.data.local.database.dao.TransactionReportDao
import br.com.comercio.data.local.security.KeyManager
import br.com.comercio.data.model.CategoryBudgetEntity
import br.com.comercio.data.model.RecurringExclusionEntity
import br.com.comercio.data.model.RecurringFrequency
import br.com.comercio.data.model.RecurringTransactionEntity
import br.com.comercio.data.model.RecurringTransactionVersionEntity
import br.com.comercio.data.model.TransactionEntity
import br.com.comercio.domain.recurring.RecurringPeriodKey
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Calendar

@Database(
    entities = [
        TransactionEntity::class,
        RecurringTransactionEntity::class,
        RecurringTransactionVersionEntity::class,
        RecurringExclusionEntity::class,
        CategoryBudgetEntity::class
    ],
    version = 7,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun transactionDao(): TransactionDao

    abstract fun transactionReportDao(): TransactionReportDao

    abstract fun recurringTransactionDao(): RecurringTransactionDao

    abstract fun recurringTransactionVersionDao(): RecurringTransactionVersionDao

    abstract fun recurringExclusionDao(): RecurringExclusionDao

    abstract fun categoryBudgetDao(): CategoryBudgetDao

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

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `recurring_exclusions` (" +
                        "`recurringId` TEXT NOT NULL, " +
                        "`periodKey` TEXT NOT NULL, " +
                        "PRIMARY KEY(`recurringId`, `periodKey`))"
                )
            }
        }

        internal val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("PRAGMA foreign_keys=OFF")

                db.execSQL(
                    "CREATE TABLE `transactions_new` (" +
                        "`id` TEXT NOT NULL, " +
                        "`type` TEXT NOT NULL, " +
                        "`amount` INTEGER NOT NULL, " +
                        "`category` TEXT NOT NULL, " +
                        "`timestamp` INTEGER NOT NULL, " +
                        "`description` TEXT NOT NULL, " +
                        "`recurringTransactionId` TEXT, " +
                        "`recurringPeriodKey` TEXT, " +
                        "PRIMARY KEY(`id`))"
                )
                db.query(
                    "SELECT `id`, `type`, `amount`, `category`, `timestamp`, `description`, " +
                        "`recurringTransactionId` FROM `transactions`"
                ).use { cursor ->
                    while (cursor.moveToNext()) {
                        val amountCents = BigDecimal(cursor.getString(2))
                            .setScale(2, RoundingMode.HALF_UP)
                            .movePointRight(2)
                            .longValueExact()
                        db.execSQL(
                            "INSERT INTO `transactions_new` " +
                                "(`id`, `type`, `amount`, `category`, `timestamp`, `description`, `recurringTransactionId`) " +
                                "VALUES (?, ?, ?, ?, ?, ?, ?)",
                            arrayOf<Any?>(
                                cursor.getString(0),
                                cursor.getString(1),
                                amountCents,
                                cursor.getString(3),
                                cursor.getLong(4),
                                cursor.getString(5),
                                cursor.getString(6)
                            )
                        )
                    }
                }
                db.execSQL("DROP TABLE `transactions`")
                db.execSQL("ALTER TABLE `transactions_new` RENAME TO `transactions`")
                db.execSQL("CREATE INDEX `index_transactions_type` ON `transactions` (`type`)")
                db.execSQL("CREATE INDEX `index_transactions_category` ON `transactions` (`category`)")
                db.execSQL("CREATE INDEX `index_transactions_timestamp_type` ON `transactions` (`timestamp`, `type`)")
                db.execSQL(
                    "CREATE TABLE `recurring_transactions_new` (" +
                        "`id` TEXT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`amount` INTEGER NOT NULL, " +
                        "`dueDay` INTEGER NOT NULL, " +
                        "`dueMonth` INTEGER, " +
                        "`category` TEXT NOT NULL, " +
                        "`type` TEXT NOT NULL, " +
                        "`frequency` TEXT NOT NULL, " +
                        "`active` INTEGER NOT NULL, " +
                        "`lastProcessedPeriodKey` TEXT, " +
                        "`lastProcessedAt` INTEGER, " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))"
                )
                db.query(
                    "SELECT `id`, `name`, `amount`, `dueDay`, `dueMonth`, `category`, `type`, `frequency`, `active`, " +
                        "`lastProcessedPeriodKey`, `lastProcessedAt`, `createdAt` " +
                        "FROM `recurring_transactions`"
                ).use { cursor ->
                    while (cursor.moveToNext()) {
                        val amountCents = BigDecimal(cursor.getString(2))
                            .setScale(2, RoundingMode.HALF_UP)
                            .movePointRight(2)
                            .longValueExact()
                        db.execSQL(
                            "INSERT INTO `recurring_transactions_new` " +
                                "(`id`, `name`, `amount`, `dueDay`, `dueMonth`, `category`, `type`, `frequency`, `active`, " +
                                "`lastProcessedPeriodKey`, `lastProcessedAt`, `createdAt`) " +
                                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                            arrayOf<Any?>(
                                cursor.getString(0),
                                cursor.getString(1),
                                amountCents,
                                cursor.getInt(3),
                                if (cursor.isNull(4)) null else cursor.getInt(4),
                                cursor.getString(5),
                                cursor.getString(6),
                                cursor.getString(7),
                                cursor.getInt(8),
                                cursor.getString(9),
                                if (cursor.isNull(10)) null else cursor.getLong(10),
                                cursor.getLong(11)
                            )
                        )
                    }
                }
                db.execSQL("DROP TABLE `recurring_transactions`")
                db.execSQL("ALTER TABLE `recurring_transactions_new` RENAME TO `recurring_transactions`")
                db.execSQL("CREATE INDEX `index_recurring_transactions_active` ON `recurring_transactions` (`active`)")
                db.execSQL(
                    "CREATE INDEX `index_recurring_transactions_active_dueDay` " +
                        "ON `recurring_transactions` (`active`, `dueDay`)"
                )
                db.query(
                    "SELECT `transactions`.`id`, `transactions`.`recurringTransactionId`, " +
                        "`transactions`.`timestamp`, " +
                        "`recurring_transactions`.`frequency` " +
                        "FROM `transactions` INNER JOIN `recurring_transactions` " +
                        "ON `transactions`.`recurringTransactionId` = `recurring_transactions`.`id` " +
                        "WHERE `transactions`.`recurringTransactionId` IS NOT NULL"
                ).use { cursor ->
                    val assignedPeriods = mutableSetOf<String>()
                    while (cursor.moveToNext()) {
                        val recurringId = cursor.getString(1)
                        val calendar = Calendar.getInstance().apply {
                            timeInMillis = cursor.getLong(2)
                        }
                        val periodKey = RecurringPeriodKey.forTimestamp(
                            RecurringFrequency.valueOf(cursor.getString(3)),
                            calendar
                        )
                        if (assignedPeriods.add("$recurringId|$periodKey")) {
                            db.execSQL(
                                "UPDATE `transactions` SET `recurringPeriodKey` = ? WHERE `id` = ?",
                                arrayOf<Any?>(periodKey, cursor.getString(0))
                            )
                        }
                    }
                }
                db.execSQL(
                    "CREATE UNIQUE INDEX `index_transactions_recurringTransactionId_recurringPeriodKey` " +
                        "ON `transactions` (`recurringTransactionId`, `recurringPeriodKey`)"
                )
                db.execSQL("PRAGMA foreign_keys=ON")
            }
        }

        internal val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `recurring_transaction_versions` (" +
                        "`recurringId` TEXT NOT NULL, " +
                        "`effectiveAt` INTEGER NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`amount` INTEGER NOT NULL, " +
                        "`dueDay` INTEGER NOT NULL, " +
                        "`dueMonth` INTEGER, " +
                        "`category` TEXT NOT NULL, " +
                        "`type` TEXT NOT NULL, " +
                        "`frequency` TEXT NOT NULL, " +
                        "PRIMARY KEY(`recurringId`, `effectiveAt`))"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_recurring_transaction_versions_recurringId_effectiveAt` " +
                        "ON `recurring_transaction_versions` (`recurringId`, `effectiveAt`)"
                )
                db.execSQL(
                    "INSERT INTO `recurring_transaction_versions` " +
                        "(`recurringId`, `effectiveAt`, `name`, `amount`, `dueDay`, `dueMonth`, " +
                        "`category`, `type`, `frequency`) " +
                        "SELECT `id`, `createdAt`, `name`, `amount`, `dueDay`, `dueMonth`, " +
                        "`category`, `type`, `frequency` FROM `recurring_transactions`"
                )
            }
        }

        internal val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP INDEX IF EXISTS `index_transactions_type`")
                db.execSQL("DROP INDEX IF EXISTS `index_transactions_timestamp_type`")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_transactions_timestamp` " +
                        "ON `transactions` (`timestamp`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_transactions_type_timestamp` " +
                        "ON `transactions` (`type`, `timestamp`)"
                )
                db.execSQL("DROP INDEX IF EXISTS `index_recurring_transactions_active`")
                db.execSQL(
                    "DROP INDEX IF EXISTS " +
                        "`index_recurring_transaction_versions_recurringId_effectiveAt`"
                )
            }
        }

        internal val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `category_budgets` (" +
                        "`category` TEXT NOT NULL, " +
                        "`monthlyLimitCents` INTEGER NOT NULL, " +
                        "`updatedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`category`))"
                )
            }
        }

        fun getInstance(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: build(context).also { instance = it }
            }

        private fun build(context: Context): AppDatabase {
            System.loadLibrary("sqlcipher")
            val passphrase = KeyManager.getOrCreateDatabasePassphrase(
                context = context,
                databaseExists = context.getDatabasePath(DB_NAME).exists()
            )
            val cipherFactory = SupportOpenHelperFactory(passphrase)
            return Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                DB_NAME
            )
                .openHelperFactory(cipherFactory)
                .addMigrations(
                    MIGRATION_1_2,
                    MIGRATION_2_3,
                    MIGRATION_3_4,
                    MIGRATION_4_5,
                    MIGRATION_5_6,
                    MIGRATION_6_7
                )
                .build()
        }
    }
}
