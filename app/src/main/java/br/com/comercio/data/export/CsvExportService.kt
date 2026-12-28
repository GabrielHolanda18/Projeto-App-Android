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
            cleanupOldExports()
            return@withContext CsvExportResult.Error(CsvExportError.EMPTY_SOURCE)
        }

        val file = File(directory, "comercio_${UUID.randomUUID()}.csv")
        var succeededFile: File? = null

        try {
            file.bufferedWriter(Charsets.UTF_8).use { writer ->
                formatter.write(transactions, writer)
            }
            succeededFile = file
            CsvExportResult.Success(file)
        } catch (e: FileNotFoundException) {
            CsvExportResult.Error(CsvExportError.PERMISSION_DENIED, e)
        } catch (e: SecurityException) {
            CsvExportResult.Error(CsvExportError.PERMISSION_DENIED, e)
        } catch (e: IOException) {
            CsvExportResult.Error(categorize(e), e)
        } finally {
            cleanupOldExports(exclude = succeededFile)
        }
    }

    private fun cleanupOldExports(exclude: File? = null) {
        directory.listFiles { candidate ->
            candidate != exclude &&
                candidate.name.startsWith("comercio_") &&
                candidate.extension == "csv"
        }?.forEach(File::delete)
    }

    private fun categorize(e: IOException): CsvExportError =
        if (e.message.orEmpty().contains("No space", ignoreCase = true)) {
            CsvExportError.DISK_FULL
        } else {
            CsvExportError.IO_FAILURE
        }
}
