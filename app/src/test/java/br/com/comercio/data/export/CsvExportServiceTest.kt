package br.com.comercio.data.export

import br.com.comercio.data.model.TransactionEntity
import br.com.comercio.data.model.TransactionType
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import br.com.comercio.domain.repository.TransactionRepository
import io.mockk.every
import io.mockk.mockk
import java.io.File
import java.io.IOException
import java.nio.file.Files
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Test

class CsvExportServiceTest {

    @Test
    fun leadingEqualsIsEscapedWithApostrophe() {
        assertEquals("'=CMD()", CsvSanitizer.escapeField("=CMD()"))
    }

    @Test
    fun leadingPlusIsEscapedWithApostrophe() {
        assertEquals("'+1+1", CsvSanitizer.escapeField("+1+1"))
    }

    @Test
    fun leadingMinusIsEscapedWithApostrophe() {
        assertEquals("'-1+1", CsvSanitizer.escapeField("-1+1"))
    }

    @Test
    fun leadingAtIsEscapedWithApostrophe() {
        assertEquals("'@SUM", CsvSanitizer.escapeField("@SUM"))
    }

    @Test
    fun embeddedSpecialCharacterIsNotEscaped() {
        assertEquals("1+1", CsvSanitizer.escapeField("1+1"))
    }

    @Test
    fun newlinesAreStripped() {
        assertEquals("a b c", CsvSanitizer.escapeField("a\r\nb\nc"))
    }

    @Test
    fun tabLeadingFormulaIsQuotedAndEscaped() {
        assertEquals("\"'\t=CMD()\"", CsvSanitizer.escapeField("\t=CMD()"))
    }

    @Test
    fun fieldWithCommaIsQuoted() {
        assertEquals("\"a,b\"", CsvSanitizer.escapeField("a,b"))
    }

    @Test
    fun embeddedQuotesAreDoubled() {
        assertEquals("\"say \"\"hi\"\"\"", CsvSanitizer.escapeField("say \"hi\""))
    }

    @Test
    fun plainFieldIsUnchanged() {
        assertEquals("Mercado", CsvSanitizer.escapeField("Mercado"))
    }

    @Test
    fun formatterEscapesFormulaInjectionInRow() {
        val transaction = TransactionEntity.create(
            type = TransactionType.INCOME,
            amount = BigDecimal("49.90"),
            category = "=1+1",
            description = "Nota\r\nfiscal",
            timestamp = 1_700_000_000_000L
        )

        val csv = CsvFormatter.format(listOf(transaction))

        assertTrue(csv.startsWith("Tipo,Categoria,Descrição,Valor,Data\n"))
        assertTrue(csv.contains("INCOME,'=1+1,Nota fiscal,49.90,"))
        assertFalse(csv.contains("UNSAFE"))
    }

    @Test
    fun unicodeWhitespaceAndFormatControlsBeforeFormulaAreEscaped() {
        assertEquals("'\u00A0=CMD()", CsvSanitizer.escapeField("\u00A0=CMD()"))
        assertEquals("'\uFEFF=CMD()", CsvSanitizer.escapeField("\uFEFF=CMD()"))
        assertEquals("'\u200B+1+1", CsvSanitizer.escapeField("\u200B+1+1"))
        assertEquals("\"'\u000B=CMD()\"", CsvSanitizer.escapeField("\u000B=CMD()"))
        assertEquals("\"'\u000C@SUM\"", CsvSanitizer.escapeField("\u000C@SUM"))
        assertEquals("\"a\u000Bb\"", CsvSanitizer.escapeField("a\u000Bb"))
        assertEquals("\"a\u000Cb\"", CsvSanitizer.escapeField("a\u000Cb"))
    }

    @Test
    fun exportAllCleansOldExportsOnEmptySource() = runTest {
        val dir = Files.createTempDirectory("csv_empty_test").toFile()
        try {
            val stale = File(dir, "comercio_stale.csv").apply { writeText("old") }
            val unrelated = File(dir, "other.txt").apply { writeText("keep") }
            val repo = mockk<TransactionRepository> {
                every { observeAll() } returns flowOf(emptyList())
            }

            val result = CsvExportService(repo, dir).exportAll()

            assertTrue(result is CsvExportResult.Error)
            assertEquals(CsvExportError.EMPTY_SOURCE, (result as CsvExportResult.Error).reason)
            assertFalse(stale.exists())
            assertTrue(unrelated.exists())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun exportAllCleansOldAndPartialFilesOnIoFailure() = runTest {
        val dir = Files.createTempDirectory("csv_fail_test").toFile()
        try {
            val stale = File(dir, "comercio_stale.csv").apply { writeText("old") }
            val tx = TransactionEntity.create(
                type = TransactionType.EXPENSE,
                amount = BigDecimal("10.00"),
                category = "Teste",
                description = "Falha"
            )
            val repo = mockk<TransactionRepository> {
                every { observeAll() } returns flowOf(listOf(tx))
            }
            val failingFormatter = mockk<CsvFormatter> {
                every { write(any(), any()) } throws IOException("No space left")
            }

            val result = CsvExportService(repo, dir, failingFormatter).exportAll()

            assertTrue(result is CsvExportResult.Error)
            assertEquals(CsvExportError.DISK_FULL, (result as CsvExportResult.Error).reason)
            assertFalse(stale.exists())
            assertTrue(dir.listFiles().orEmpty().none { it.name.startsWith("comercio_") })
        } finally {
            dir.deleteRecursively()
        }
    }
}
