package br.com.comercio.data.repository

import android.content.Context
import br.com.comercio.data.local.database.AppDatabase
import br.com.comercio.domain.repository.AppSecurityRepository
import br.com.comercio.domain.repository.CategoryBudgetRepository
import br.com.comercio.domain.repository.EstablishmentRepository
import br.com.comercio.domain.repository.RecurringTransactionRepository
import br.com.comercio.domain.repository.TransactionRepository

object RepositoryProvider {

    @Volatile
    private var appSecurityRepository: AppSecurityRepository? = null

    @Volatile
    private var establishmentRepository: EstablishmentRepository? = null

    @Volatile
    private var transactionRepository: TransactionRepository? = null

    @Volatile
    private var recurringTransactionRepository: RecurringTransactionRepository? = null

    @Volatile
    private var categoryBudgetRepository: CategoryBudgetRepository? = null

    fun provideAppSecurityRepository(context: Context): AppSecurityRepository =
        appSecurityRepository ?: synchronized(this) {
            appSecurityRepository ?: AppSecurityRepositoryImpl(context.applicationContext)
                .also { appSecurityRepository = it }
        }

    fun provideEstablishmentRepository(context: Context): EstablishmentRepository =
        establishmentRepository ?: synchronized(this) {
            establishmentRepository ?: EstablishmentRepositoryImpl(context.applicationContext)
                .also { establishmentRepository = it }
        }

    fun provideTransactionRepository(context: Context): TransactionRepository =
        transactionRepository ?: synchronized(this) {
            transactionRepository ?: AppDatabase.getInstance(context.applicationContext).let { database ->
                TransactionRepositoryImpl(
                    transactionDao = database.transactionDao(),
                    transactionReportDao = database.transactionReportDao(),
                    recurringDao = database.recurringTransactionDao(),
                    recurringVersionDao = database.recurringTransactionVersionDao(),
                    recurringExclusionDao = database.recurringExclusionDao()
                )
            }.also { transactionRepository = it }
        }

    fun provideRecurringTransactionRepository(context: Context): RecurringTransactionRepository =
        recurringTransactionRepository ?: synchronized(this) {
            recurringTransactionRepository ?:
                AppDatabase.getInstance(context.applicationContext).let { database ->
                    RecurringTransactionRepositoryImpl(
                        recurringDao = database.recurringTransactionDao(),
                        versionDao = database.recurringTransactionVersionDao(),
                        transactionDao = database.transactionDao(),
                        exclusionDao = database.recurringExclusionDao(),
                        database = database
                    )
                }.also { recurringTransactionRepository = it }
        }

    fun provideCategoryBudgetRepository(context: Context): CategoryBudgetRepository =
        categoryBudgetRepository ?: synchronized(this) {
            categoryBudgetRepository ?:
                AppDatabase.getInstance(context.applicationContext).let { database ->
                    CategoryBudgetRepositoryImpl(
                        dao = database.categoryBudgetDao()
                    )
                }.also { categoryBudgetRepository = it }
        }
}
