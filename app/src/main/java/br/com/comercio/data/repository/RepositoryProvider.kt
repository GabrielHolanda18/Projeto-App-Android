package br.com.comercio.data.repository

import android.content.Context
import br.com.comercio.data.local.database.AppDatabase
import br.com.comercio.domain.repository.EstablishmentRepository
import br.com.comercio.domain.repository.AppSecurityRepository
import br.com.comercio.domain.repository.RecurringTransactionRepository
import br.com.comercio.domain.repository.TransactionRepository

object RepositoryProvider {

    fun provideAppSecurityRepository(context: Context): AppSecurityRepository {
        return AppSecurityRepositoryImpl(context.applicationContext)
    }

    fun provideEstablishmentRepository(context: Context): EstablishmentRepository {
        return EstablishmentRepositoryImpl(context.applicationContext)
    }

    fun provideTransactionRepository(context: Context): TransactionRepository {
        val database = AppDatabase.getInstance(context.applicationContext)
        return TransactionRepositoryImpl(
            transactionDao = database.transactionDao(),
            transactionReportDao = database.transactionReportDao(),
            recurringDao = database.recurringTransactionDao(),
            recurringVersionDao = database.recurringTransactionVersionDao(),
            recurringExclusionDao = database.recurringExclusionDao()
        )
    }

    fun provideRecurringTransactionRepository(context: Context): RecurringTransactionRepository {
        val database = AppDatabase.getInstance(context.applicationContext)
        return RecurringTransactionRepositoryImpl(
            recurringDao = database.recurringTransactionDao(),
            versionDao = database.recurringTransactionVersionDao(),
            transactionDao = database.transactionDao(),
            exclusionDao = database.recurringExclusionDao(),
            database = database
        )
    }
}
