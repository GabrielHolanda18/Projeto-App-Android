package br.com.comercio.data.export

import br.com.comercio.data.model.TransactionEntity
import br.com.comercio.data.model.TransactionType
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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
}
