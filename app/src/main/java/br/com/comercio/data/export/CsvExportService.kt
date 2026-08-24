package br.com.comercio.data.export

import br.com.comercio.domain.repository.TransactionRepository
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

class CsvExportService(
    private val repository: TransactionRepository,
    private val directory: File,
    private val formatter: CsvFormatter = CsvFormatter
) {

    suspend fun exportAll(): CsvExportResult = withContext(Dispatchers.IO) {
        val transactions = try {
            repository.observeAll().first()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return@withContext CsvExportResult.Error(CsvExportError.IO_FAILURE, e)
        }

        if (transactions.isEmpty()) {
            return@withContext CsvExportResult.Error(CsvExportError.EMPTY_SOURCE)
        }

        val file = File(directory, "comercio_${UUID.randomUUID()}.csv")

        try {
            file.bufferedWriter(Charsets.UTF_8).use { writer ->
                formatter.write(transactions, writer)
            }
            directory.listFiles { candidate ->
                candidate != file && candidate.name.startsWith("comercio_") && candidate.extension == "csv"
            }?.forEach(File::delete)
            CsvExportResult.Success(file)
        } catch (e: FileNotFoundException) {
            file.delete()
            CsvExportResult.Error(CsvExportError.PERMISSION_DENIED, e)
        } catch (e: SecurityException) {
            file.delete()
            CsvExportResult.Error(CsvExportError.PERMISSION_DENIED, e)
        } catch (e: IOException) {
            file.delete()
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
