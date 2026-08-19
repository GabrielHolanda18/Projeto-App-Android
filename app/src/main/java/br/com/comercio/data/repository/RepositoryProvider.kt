package br.com.comercio.data.repository

import android.content.Context
import br.com.comercio.data.local.database.AppDatabase
import br.com.comercio.domain.repository.TransactionRepository

object RepositoryProvider {

    fun provideTransactionRepository(context: Context): TransactionRepository {
        val database = AppDatabase.getInstance(context.applicationContext)
        return TransactionRepositoryImpl(
            transactionDao = database.transactionDao(),
            transactionReportDao = database.transactionReportDao()
        )
    }
}