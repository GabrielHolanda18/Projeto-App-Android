package br.com.comercio.data.export

import br.com.comercio.domain.repository.TransactionRepository
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

class CsvExportService(
    private val repository: TransactionRepository,
    private val directory: File,
    private val formatter: CsvFormatter = CsvFormatter
) {

    suspend fun exportAll(): CsvExportResult {
        val transactions = try {
            repository.observeAll().first()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return CsvExportResult.Error(CsvExportError.IO_FAILURE, e)
        }

        if (transactions.isEmpty()) {
            return CsvExportResult.Error(CsvExportError.EMPTY_SOURCE)
        }

        val csv = formatter.format(transactions)
        val file = File(directory, "comercio_${System.currentTimeMillis()}.csv")

        return try {
            file.writeText(csv, Charsets.UTF_8)
            CsvExportResult.Success(file)
        } catch (e: FileNotFoundException) {
            CsvExportResult.Error(CsvExportError.PERMISSION_DENIED, e)
        } catch (e: IOException) {
            CsvExportResult.Error(categorize(e), e)
        }
    }

    private fun categorize(e: IOException): CsvExportError =
        if (e.message.orEmpty().contains("No space", ignoreCase = true)) {
            CsvExportError.DISK_FULL
        } else {
            CsvExportError.IO_FAILURE
        }
}