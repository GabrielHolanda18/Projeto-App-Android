package br.com.comercio.presentation.ui.features.metrics

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Test

class CompactCurrencyFormatterTest {

    @Test
    fun formatsSmallValueWithoutDecimalPlaces() {
        assertEquals("R$250", formatCompactCurrency(BigDecimal("250.40")))
    }

    @Test
    fun abbreviatesThousandsAndMillions() {
        assertEquals("R$1,2k", formatCompactCurrency(BigDecimal("1200.00")))
        assertEquals("R$1,5mi", formatCompactCurrency(BigDecimal("1500000.00")))
    }

    @Test
    fun preventsNegativeExpenseLabel() {
        assertEquals("R$0", formatCompactCurrency(BigDecimal("-2.00")))
    }
}
