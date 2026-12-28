package br.com.comercio.presentation.widget

import br.com.comercio.presentation.ui.common.MASKED_CURRENCY_TEXT
import br.com.comercio.presentation.ui.common.formatCurrency
import java.math.BigDecimal
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetSummaryFormatterTest {

    private val utc: TimeZone = TimeZone.getTimeZone("UTC")

    @Test
    fun masksAllValuesWhenAppProtectionEnabled() {
        val snapshot = WidgetSummarySnapshot(
            balance = BigDecimal("1500.00"),
            income = BigDecimal("2500.00"),
            expense = BigDecimal("1000.00"),
            privacyEnabled = false,
            updatedAtMillis = epochMillisUtc(2026, Calendar.DECEMBER, 28, 14, 30)
        )

        val model = WidgetSummaryFormatter.format(
            snapshot = snapshot,
            protectionEnabled = true,
            timeZone = utc
        )

        assertTrue(model.isMasked)
        assertFalse(model.isNegativeBalance)
        assertEquals(MASKED_CURRENCY_TEXT, model.balanceText)
        assertEquals(MASKED_CURRENCY_TEXT, model.incomeText)
        assertEquals(MASKED_CURRENCY_TEXT, model.expenseText)
        assertEquals("Protegido", model.updatedLabel)
    }

    @Test
    fun masksAllValuesWhenPrivacyEnabledEvenIfProtectionDisabled() {
        val snapshot = WidgetSummarySnapshot(
            balance = BigDecimal("-320.45"),
            income = BigDecimal("500.00"),
            expense = BigDecimal("820.45"),
            privacyEnabled = true,
            updatedAtMillis = epochMillisUtc(2026, Calendar.DECEMBER, 28, 14, 30)
        )

        val model = WidgetSummaryFormatter.format(
            snapshot = snapshot,
            protectionEnabled = false,
            timeZone = utc
        )

        assertTrue(model.isMasked)
        assertFalse(model.isNegativeBalance)
        assertEquals(MASKED_CURRENCY_TEXT, model.balanceText)
        assertEquals(MASKED_CURRENCY_TEXT, model.incomeText)
        assertEquals(MASKED_CURRENCY_TEXT, model.expenseText)
        assertEquals("Privacidade ativa", model.updatedLabel)
    }

    @Test
    fun masksAllValuesWhenSnapshotMissingAndProtectionEnabled() {
        val model = WidgetSummaryFormatter.format(
            snapshot = null,
            protectionEnabled = true,
            timeZone = utc
        )

        assertTrue(model.isMasked)
        assertEquals(MASKED_CURRENCY_TEXT, model.balanceText)
        assertEquals(MASKED_CURRENCY_TEXT, model.incomeText)
        assertEquals(MASKED_CURRENCY_TEXT, model.expenseText)
        assertEquals("Protegido", model.updatedLabel)
    }

    @Test
    fun formatsMonetaryValuesAndTimestampWhenUnprotectedAndPrivacyDisabled() {
        val balance = BigDecimal("1250.50")
        val income = BigDecimal("3000.00")
        val expense = BigDecimal("1749.50")
        val timestamp = epochMillisUtc(2026, Calendar.MARCH, 5, 9, 7)
        val snapshot = WidgetSummarySnapshot(
            balance = balance,
            income = income,
            expense = expense,
            privacyEnabled = false,
            updatedAtMillis = timestamp
        )

        val model = WidgetSummaryFormatter.format(
            snapshot = snapshot,
            protectionEnabled = false,
            timeZone = utc
        )

        assertFalse(model.isMasked)
        assertFalse(model.isNegativeBalance)
        assertEquals(formatCurrency(balance), model.balanceText)
        assertEquals(formatCurrency(income), model.incomeText)
        assertEquals(formatCurrency(expense), model.expenseText)
        assertEquals("Atualizado 05/03 09:07", model.updatedLabel)
    }

    @Test
    fun marksNegativeBalanceWhenVisible() {
        val balance = BigDecimal("-420.75")
        val snapshot = WidgetSummarySnapshot(
            balance = balance,
            income = BigDecimal("100.00"),
            expense = BigDecimal("520.75"),
            privacyEnabled = false,
            updatedAtMillis = epochMillisUtc(2026, Calendar.JUNE, 12, 18, 45)
        )

        val model = WidgetSummaryFormatter.format(
            snapshot = snapshot,
            protectionEnabled = false,
            timeZone = utc
        )

        assertFalse(model.isMasked)
        assertTrue(model.isNegativeBalance)
        assertEquals(formatCurrency(balance), model.balanceText)
    }

    @Test
    fun formatsZeroValuesWhenSnapshotMissingAndProtectionDisabled() {
        val model = WidgetSummaryFormatter.format(
            snapshot = null,
            protectionEnabled = false,
            timeZone = utc
        )

        val zeroFormatted = formatCurrency(BigDecimal.ZERO)
        assertFalse(model.isMasked)
        assertFalse(model.isNegativeBalance)
        assertEquals(zeroFormatted, model.balanceText)
        assertEquals(zeroFormatted, model.incomeText)
        assertEquals(zeroFormatted, model.expenseText)
        assertEquals("Toque para abrir", model.updatedLabel)
    }

    @Test
    fun currentMonthTitleAndBoundsHandleDecemberYearRollover() {
        val reference = epochMillisUtc(2026, Calendar.DECEMBER, 28, 17, 50)
        assertEquals(
            "Resumo • Dezembro",
            WidgetSummaryFormatter.currentMonthTitle(reference, utc)
        )

        val (start, end) = WidgetUpdater.currentMonthBounds(reference, utc)
        assertEquals(epochMillisUtc(2026, Calendar.DECEMBER, 1, 0, 0), start)
        assertEquals(epochMillisUtc(2027, Calendar.JANUARY, 1, 0, 0), end)
    }

    @Test
    fun redactsPersistedFinancialValuesWhenProtectionOrPrivacyEnabled() {
        val timestamp = epochMillisUtc(2026, Calendar.DECEMBER, 28, 18, 0)
        val unprotectedSnapshot = WidgetSummarySnapshot(
            balance = BigDecimal("1500.00"),
            income = BigDecimal("2500.00"),
            expense = BigDecimal("1000.00"),
            privacyEnabled = false,
            updatedAtMillis = timestamp
        )
        val privateSnapshot = unprotectedSnapshot.copy(privacyEnabled = true)

        assertTrue(WidgetSummaryStore.shouldRedact(protectionEnabled = true, privacyEnabled = false))
        assertTrue(WidgetSummaryStore.shouldRedact(protectionEnabled = false, privacyEnabled = true))
        assertTrue(WidgetSummaryStore.shouldRedact(protectionEnabled = true, privacyEnabled = true))
        assertFalse(WidgetSummaryStore.shouldRedact(protectionEnabled = false, privacyEnabled = false))

        val protectedPersisted = WidgetSummaryStore.toPersistedSummary(
            snapshot = unprotectedSnapshot,
            protectionEnabled = true
        )
        assertNull(protectedPersisted.balance)
        assertNull(protectedPersisted.income)
        assertNull(protectedPersisted.expense)
        assertFalse(protectedPersisted.privacyEnabled)
        assertEquals(timestamp, protectedPersisted.updatedAtMillis)

        val privatePersisted = WidgetSummaryStore.toPersistedSummary(
            snapshot = privateSnapshot,
            protectionEnabled = false
        )
        assertNull(privatePersisted.balance)
        assertNull(privatePersisted.income)
        assertNull(privatePersisted.expense)
        assertTrue(privatePersisted.privacyEnabled)
        assertEquals(timestamp, privatePersisted.updatedAtMillis)

        val visiblePersisted = WidgetSummaryStore.toPersistedSummary(
            snapshot = unprotectedSnapshot,
            protectionEnabled = false
        )
        assertEquals("1500.00", visiblePersisted.balance)
        assertEquals("2500.00", visiblePersisted.income)
        assertEquals("1000.00", visiblePersisted.expense)
        assertFalse(visiblePersisted.privacyEnabled)
        assertEquals(timestamp, visiblePersisted.updatedAtMillis)
    }

    private fun epochMillisUtc(
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        minute: Int
    ): Long = Calendar.getInstance(utc).apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, month)
        set(Calendar.DAY_OF_MONTH, day)
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}
