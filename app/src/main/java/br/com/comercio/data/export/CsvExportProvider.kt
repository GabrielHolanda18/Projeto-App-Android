package br.com.comercio.data.export

import android.content.Context
import br.com.comercio.data.repository.RepositoryProvider

object CsvExportProvider {

    fun provide(context: Context): CsvExportService =
        CsvExportService(
            repository = RepositoryProvider.provideTransactionRepository(context),
            directory = context.cacheDir
        )
}