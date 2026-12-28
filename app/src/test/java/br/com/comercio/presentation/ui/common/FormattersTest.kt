package br.com.comercio.presentation.ui.common

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Test

class FormattersTest {

    @Test
    fun formatCurrencyMasksValueWhenPrivacyModeEnabled() {
        val amount = BigDecimal("1234.56")
        assertEquals(MASKED_CURRENCY_TEXT, formatCurrency(amount, privacyMode = true))
        assertEquals(formatCurrency(amount), formatCurrency(amount, privacyMode = false))
    }
}
