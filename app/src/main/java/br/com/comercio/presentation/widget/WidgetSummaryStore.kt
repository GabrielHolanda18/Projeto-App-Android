package br.com.comercio.presentation.widget

import android.content.Context
import br.com.comercio.data.local.preferences.AppSecurityPreferences
import br.com.comercio.presentation.ui.common.MASKED_CURRENCY_TEXT
import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

data class WidgetSummarySnapshot(
    val balance: BigDecimal,
    val income: BigDecimal,
    val expense: BigDecimal,
    val privacyEnabled: Boolean,
    val updatedAtMillis: Long
)

data class WidgetDisplayModel(
    val balanceText: String,
    val incomeText: String,
    val expenseText: String,
    val updatedLabel: String,
    val isMasked: Boolean,
    val isNegativeBalance: Boolean
)

object WidgetSummaryStore {

    private const val PREFERENCES_NAME = "br.com.comercio.widget_summary"
    private const val KEY_BALANCE = "widget_balance"
    private const val KEY_INCOME = "widget_income"
    private const val KEY_EXPENSE = "widget_expense"
    private const val KEY_PRIVACY_ENABLED = "widget_privacy_enabled"
    private const val KEY_UPDATED_AT = "widget_updated_at"

    internal data class PersistedWidgetSummary(
        val balance: String?,
        val income: String?,
        val expense: String?,
        val privacyEnabled: Boolean,
        val updatedAtMillis: Long
    )

    internal fun shouldRedact(protectionEnabled: Boolean, privacyEnabled: Boolean): Boolean =
        protectionEnabled || privacyEnabled

    internal fun toPersistedSummary(
        snapshot: WidgetSummarySnapshot,
        protectionEnabled: Boolean
    ): PersistedWidgetSummary {
        val redacted = shouldRedact(
            protectionEnabled = protectionEnabled,
            privacyEnabled = snapshot.privacyEnabled
        )
        return PersistedWidgetSummary(
            balance = if (redacted) null else snapshot.balance.toPlainString(),
            income = if (redacted) null else snapshot.income.toPlainString(),
            expense = if (redacted) null else snapshot.expense.toPlainString(),
            privacyEnabled = snapshot.privacyEnabled,
            updatedAtMillis = snapshot.updatedAtMillis
        )
    }

    fun save(
        context: Context,
        snapshot: WidgetSummarySnapshot,
        protectionEnabled: Boolean = AppSecurityPreferences.isProtectionEnabled(context)
    ): Boolean {
        val persisted = toPersistedSummary(snapshot, protectionEnabled)
        val editor = preferences(context).edit()
            .putBoolean(KEY_PRIVACY_ENABLED, persisted.privacyEnabled)
            .putLong(KEY_UPDATED_AT, persisted.updatedAtMillis)
        if (persisted.balance == null || persisted.income == null || persisted.expense == null) {
            editor
                .remove(KEY_BALANCE)
                .remove(KEY_INCOME)
                .remove(KEY_EXPENSE)
        } else {
            editor
                .putString(KEY_BALANCE, persisted.balance)
                .putString(KEY_INCOME, persisted.income)
                .putString(KEY_EXPENSE, persisted.expense)
        }
        return editor.commit()
    }

    fun read(context: Context): WidgetSummarySnapshot? {
        val prefs = preferences(context)
        if (!prefs.contains(KEY_UPDATED_AT)) return null
        return WidgetSummarySnapshot(
            balance = parseAmount(prefs.getString(KEY_BALANCE, null)),
            income = parseAmount(prefs.getString(KEY_INCOME, null)),
            expense = parseAmount(prefs.getString(KEY_EXPENSE, null)),
            privacyEnabled = prefs.getBoolean(KEY_PRIVACY_ENABLED, false),
            updatedAtMillis = prefs.getLong(KEY_UPDATED_AT, 0L)
        )
    }

    fun isPrivacyEnabled(context: Context): Boolean =
        preferences(context).getBoolean(KEY_PRIVACY_ENABLED, false)

    fun setPrivacyEnabled(context: Context, enabled: Boolean) {
        val editor = preferences(context).edit()
            .putBoolean(KEY_PRIVACY_ENABLED, enabled)
        if (enabled) {
            editor
                .remove(KEY_BALANCE)
                .remove(KEY_INCOME)
                .remove(KEY_EXPENSE)
        }
        editor.apply()
    }

    fun clearFinancialValues(context: Context) {
        preferences(context).edit()
            .remove(KEY_BALANCE)
            .remove(KEY_INCOME)
            .remove(KEY_EXPENSE)
            .apply()
    }

    fun clear(context: Context): Boolean =
        preferences(context).edit()
            .clear()
            .commit()

    private fun parseAmount(raw: String?): BigDecimal =
        raw?.toBigDecimalOrNull() ?: BigDecimal.ZERO

    private fun preferences(context: Context) = context.applicationContext
        .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
}

object WidgetSummaryFormatter {

    private val ptBrLocale: Locale = Locale.forLanguageTag("pt-BR")

    private val monthNamesPt = arrayOf(
        "Janeiro",
        "Fevereiro",
        "Março",
        "Abril",
        "Maio",
        "Junho",
        "Julho",
        "Agosto",
        "Setembro",
        "Outubro",
        "Novembro",
        "Dezembro"
    )

    fun format(
        snapshot: WidgetSummarySnapshot?,
        protectionEnabled: Boolean,
        timeZone: TimeZone = TimeZone.getDefault()
    ): WidgetDisplayModel {
        val isMasked = protectionEnabled || (snapshot?.privacyEnabled == true)
        if (isMasked) {
            return WidgetDisplayModel(
                balanceText = MASKED_CURRENCY_TEXT,
                incomeText = MASKED_CURRENCY_TEXT,
                expenseText = MASKED_CURRENCY_TEXT,
                updatedLabel = if (protectionEnabled) "Protegido" else "Privacidade ativa",
                isMasked = true,
                isNegativeBalance = false
            )
        }

        val balance = snapshot?.balance ?: BigDecimal.ZERO
        val income = snapshot?.income ?: BigDecimal.ZERO
        val expense = snapshot?.expense ?: BigDecimal.ZERO
        val updatedLabel = if (snapshot != null && snapshot.updatedAtMillis > 0L) {
            formatUpdatedLabel(snapshot.updatedAtMillis, timeZone)
        } else {
            "Toque para abrir"
        }

        return WidgetDisplayModel(
            balanceText = formatPtBrCurrency(balance),
            incomeText = formatPtBrCurrency(income),
            expenseText = formatPtBrCurrency(expense),
            updatedLabel = updatedLabel,
            isMasked = false,
            isNegativeBalance = balance.signum() < 0
        )
    }

    fun formatPtBrCurrency(value: BigDecimal): String =
        NumberFormat.getCurrencyInstance(ptBrLocale).format(value)

    fun formatUpdatedLabel(
        updatedAtMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        if (updatedAtMillis <= 0L) return "Toque para abrir"
        val calendar = Calendar.getInstance(timeZone).apply {
            timeInMillis = updatedAtMillis
        }
        val day = calendar.get(Calendar.DAY_OF_MONTH)
        val month = calendar.get(Calendar.MONTH) + 1
        val hour = calendar.get(Calendar.HOUR_OF_DAY)
        val minute = calendar.get(Calendar.MINUTE)
        return String.format(Locale.US, "Atualizado %02d/%02d %02d:%02d", day, month, hour, minute)
    }

    fun currentMonthTitle(
        referenceMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val calendar = Calendar.getInstance(timeZone).apply {
            timeInMillis = referenceMillis
        }
        val monthIndex = calendar.get(Calendar.MONTH).coerceIn(0, monthNamesPt.lastIndex)
        return "Resumo • ${monthNamesPt[monthIndex]}"
    }
}
