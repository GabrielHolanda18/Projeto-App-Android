package br.com.comercio.domain.ocr

import java.math.BigDecimal
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiptParserTest {

    @Test
    fun parsesBrazilianSupermarketReceiptWithTotalAPagarAndChange() {
        val raw = """
            DANFE NFC-e - Documento Auxiliar
            SUPERMERCADO BOM PRECO LTDA
            CNPJ: 12.345.678/0001-99
            RUA DAS FLORES, 123 - CENTRO
            001 ARROZ 5KG         25,90
            002 FEIJAO 1KG         8,50
            003 CAFE TORRADO      18,90
            SUBTOTAL             144,50
            DESCONTO               2,00
            TOTAL A PAGAR R$ 142,50
            VALOR PAGO           200,00
            TROCO                 57,50
            Emissao: 15/03/2026 18:42:10
            Tributos aprox. R$ 18,40
        """.trimIndent()

        val parsed = ReceiptParser.parse(raw)

        assertTrue(parsed.hasAnyData)
        assertEquals(BigDecimal("142.50"), parsed.amount)
        assertEquals(14250L, parsed.amountCents)
        assertEquals("SUPERMERCADO BOM PRECO LTDA", parsed.description)
        assertEquals("Mercado", parsed.suggestedCategory)
        assertDateEquals(parsed.dateMillis, year = 2026, month = Calendar.MARCH, day = 15, hour = 18, minute = 42)
    }

    @Test
    fun parsesMultilinePixReceiptWithThousandsSeparatorAndTextMonth() {
        val raw = """
            Comprovante de transferência
            15 MAR 2026 - 14:32:00
            Valor
            R$ 1.250,75
            Destino
            Nome
            Padaria Pão Quente Ltda
            Instituição
            NU PAGAMENTOS S.A.
        """.trimIndent()

        val parsed = ReceiptParser.parse(raw)

        assertTrue(parsed.hasAnyData)
        assertEquals(BigDecimal("1250.75"), parsed.amount)
        assertEquals(125075L, parsed.amountCents)
        assertEquals("Padaria Pão Quente Ltda", parsed.description)
        assertEquals("Alimentação", parsed.suggestedCategory)
        assertDateEquals(parsed.dateMillis, year = 2026, month = Calendar.MARCH, day = 15, hour = 14, minute = 32)
    }

    @Test
    fun parsesInlinePixReceiptAndInfersTransportCategory() {
        val raw = """
            Comprovante Pix
            Valor do Pix: R$ 85,50
            Pago para: Uber do Brasil Tecnologia Ltda
            Data: 02/04/2026
        """.trimIndent()

        val parsed = ReceiptParser.parse(raw)

        assertEquals(BigDecimal("85.50"), parsed.amount)
        assertEquals(8550L, parsed.amountCents)
        assertEquals("Uber do Brasil Tecnologia Ltda", parsed.description)
        assertEquals("Transporte", parsed.suggestedCategory)
        assertDateEquals(parsed.dateMillis, year = 2026, month = Calendar.APRIL, day = 2, hour = 0, minute = 0)
    }

    @Test
    fun parsesPharmacyReceiptWithTotalOnNextLineAndShortYear() {
        val raw = """
            CUPOM FISCAL ELETRONICO - SAT
            DROGASIL S/A
            CNPJ 61.585.865/0001-51
            001 DIPIRONA 500MG  12,90
            002 VITAMINA C      54,90
            TOTAL A PAGAR
            R$ 67,80
            09/11/25
        """.trimIndent()

        val parsed = ReceiptParser.parse(raw)

        assertEquals(BigDecimal("67.80"), parsed.amount)
        assertEquals(6780L, parsed.amountCents)
        assertEquals("DROGASIL S/A", parsed.description)
        assertEquals("Saúde", parsed.suggestedCategory)
        assertDateEquals(parsed.dateMillis, year = 2025, month = Calendar.NOVEMBER, day = 9, hour = 0, minute = 0)
    }

    @Test
    fun parsesFuelStationReceiptWithValorTotalWithoutCurrencySymbol() {
        val raw = """
            POSTO IPIRANGA AUTO SERVICO
            GASOLINA COMUM 35,000 LT
            VALOR TOTAL 215,40
            20/07/2026 09:15
        """.trimIndent()

        val parsed = ReceiptParser.parse(raw)

        assertEquals(BigDecimal("215.40"), parsed.amount)
        assertEquals(21540L, parsed.amountCents)
        assertEquals("POSTO IPIRANGA AUTO SERVICO", parsed.description)
        assertEquals("Transporte", parsed.suggestedCategory)
        assertDateEquals(parsed.dateMillis, year = 2026, month = Calendar.JULY, day = 20, hour = 9, minute = 15)
    }

    @Test
    fun parsesUtilityBillAndDashSeparatedDate() {
        val raw = """
            COMPROVANTE DE PAGAMENTO
            Beneficiário: ENEL DISTRIBUICAO SAO PAULO
            Valor a pagar: R$ 189,35
            Vencimento: 10-05-2026
        """.trimIndent()

        val parsed = ReceiptParser.parse(raw)

        assertEquals(BigDecimal("189.35"), parsed.amount)
        assertEquals(18935L, parsed.amountCents)
        assertEquals("ENEL DISTRIBUICAO SAO PAULO", parsed.description)
        assertEquals("Contas", parsed.suggestedCategory)
        assertDateEquals(parsed.dateMillis, year = 2026, month = Calendar.MAY, day = 10, hour = 0, minute = 0)
    }

    @Test
    fun parsesIntegerCurrencyAndDotDecimalAmounts() {
        val integerCurrency = ReceiptParser.parse(
            """
            CINEMARK BRASIL S.A.
            TOTAL R$ 50
            """.trimIndent()
        )
        assertEquals(BigDecimal("50.00"), integerCurrency.amount)
        assertEquals(5000L, integerCurrency.amountCents)
        assertEquals("Entretenimento", integerCurrency.suggestedCategory)

        val dotDecimal = ReceiptParser.parse(
            """
            LIVRARIA KALUNGA
            TOTAL 49.90
            """.trimIndent()
        )
        assertEquals(BigDecimal("49.90"), dotDecimal.amount)
        assertEquals(4990L, dotDecimal.amountCents)
        assertEquals("Educação", dotDecimal.suggestedCategory)
    }

    @Test
    fun fallsBackToLargestCurrencyAmountWhileIgnoringDiscountAndChange() {
        val raw = """
            MAGAZINE LUIZA S/A
            CNPJ 47.960.950/0001-21
            ITEM 1 R$ 120,00
            ITEM 2 R$ 299,90
            DESCONTO R$ 350,00
            TROCO R$ 400,00
        """.trimIndent()

        val parsed = ReceiptParser.parse(raw)

        assertEquals(BigDecimal("299.90"), parsed.amount)
        assertEquals(29990L, parsed.amountCents)
        assertEquals("MAGAZINE LUIZA S/A", parsed.description)
        assertEquals("Compras", parsed.suggestedCategory)
    }

    @Test
    fun ignoresInvalidDatesWithoutThrowing() {
        val raw = """
            CONDOMINIO RESIDENCIAL SOL
            VALOR A PAGAR R$ 650,00
            Data: 29/02/2025
            Ref: 32/13/2026
        """.trimIndent()

        val parsed = ReceiptParser.parse(raw)

        assertEquals(BigDecimal("650.00"), parsed.amount)
        assertEquals("Moradia", parsed.suggestedCategory)
        assertNull(parsed.dateMillis)
    }

    @Test
    fun leavesCategoryNullForUnrecognizedMerchant() {
        val raw = """
            JOAO SILVA SERVICOS GERAIS
            TOTAL R$ 120,00
        """.trimIndent()

        val parsed = ReceiptParser.parse(raw)

        assertEquals(BigDecimal("120.00"), parsed.amount)
        assertEquals("JOAO SILVA SERVICOS GERAIS", parsed.description)
        assertNull(parsed.suggestedCategory)
    }

    @Test
    fun returnsEmptyResultForBlankOrNoiseOnlyText() {
        listOf(
            "",
            "   \n\t  ",
            "1234567890\n----***----\n00:00"
        ).forEach { input ->
            val parsed = ReceiptParser.parse(input)
            assertFalse("Expected empty result for input: '$input'", parsed.hasAnyData)
            assertNull(parsed.amount)
            assertNull(parsed.amountCents)
            assertNull(parsed.dateMillis)
            assertNull(parsed.description)
            assertNull(parsed.suggestedCategory)
        }
    }

    @Test
    fun capsRawTextBeforeRunningRegexes() {
        val padding = "X".repeat(ReceiptParser.MAX_RAW_TEXT_LENGTH)
        val rawWithTailAfterLimit = buildString {
            append("PADARIA CENTRAL\n")
            append("TOTAL R$ 15,00\n")
            append(padding)
            append("\nTOTAL A PAGAR R$ 999,99\n")
            append("FARMACIA DROGASIL\n")
        }

        val parsed = ReceiptParser.parse(rawWithTailAfterLimit)

        assertEquals(BigDecimal("15.00"), parsed.amount)
        assertEquals(1500L, parsed.amountCents)
        assertEquals("PADARIA CENTRAL", parsed.description)
        assertEquals("Alimentação", parsed.suggestedCategory)

        val onlyAfterLimit = padding + "\nTOTAL A PAGAR R$ 500,00\nSUPERMERCADO EXTRA\n"
        val parsedEmpty = ReceiptParser.parse(onlyAfterLimit)
        assertNull(parsedEmpty.amount)
        assertNull(parsedEmpty.suggestedCategory)
    }

    private fun assertDateEquals(
        dateMillis: Long?,
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        minute: Int
    ) {
        assertNotNull("Expected parsed dateMillis to be non-null", dateMillis)
        val cal = Calendar.getInstance().apply { timeInMillis = dateMillis!! }
        assertEquals(year, cal.get(Calendar.YEAR))
        assertEquals(month, cal.get(Calendar.MONTH))
        assertEquals(day, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(hour, cal.get(Calendar.HOUR_OF_DAY))
        assertEquals(minute, cal.get(Calendar.MINUTE))
    }
}
