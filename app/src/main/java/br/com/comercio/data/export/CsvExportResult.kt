package br.com.comercio.data.export

import java.io.File

sealed interface CsvExportResult {

    data class Success(val file: File) : CsvExportResult

    data class Error(
        val reason: CsvExportError,
        val cause: Throwable? = null
    ) : CsvExportResult
}

enum class CsvExportError {
    EMPTY_SOURCE,
    IO_FAILURE,
    DISK_FULL,
    PERMISSION_DENIED
}