package br.com.comercio.data.export

import br.com.comercio.data.model.TransactionEntity
import br.com.comercio.data.model.TransactionType
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class MonthlyReportData(
    val establishmentName: String,
    val periodLabel: String,
    val generatedAtMillis: Long,
    val monthStartMillis: Long,
    val monthEndMillis: Long,
    val totalIncome: BigDecimal,
    val totalExpense: BigDecimal,
    val netBalance: BigDecimal,
    val topExpenseCategories: List<CategoryExpenseBreakdown>,
    val transactions: List<MonthlyReportTransaction>
)

data class CategoryExpenseBreakdown(
    val category: String,
    val total: BigDecimal,
    val percentage: Double,
    val transactionCount: Int
)

data class MonthlyReportTransaction(
    val dateFormatted: String,
    val type: TransactionType,
    val category: String,
    val description: String,
    val amount: BigDecimal,
    val timestamp: Long
)

object PdfReportFormatter {

    const val DEFAULT_ESTABLISHMENT_NAME = "Minhas finanças"
    const val DEFAULT_MAX_TOP_CATEGORIES = 5

    private val PT_BR_LOCALE: Locale = Locale.forLanguageTag("pt-BR")
    private val ZERO_MONEY: BigDecimal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
    private val HUNDRED: BigDecimal = BigDecimal(100)
    private val WHITESPACE_REGEX = Regex("\\s+")

    private val MONTH_NAMES = arrayOf(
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

    fun currentMonthBounds(
        referenceMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Pair<Long, Long> {
        val calendar = Calendar.getInstance(timeZone).apply {
            timeInMillis = referenceMillis
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val start = calendar.timeInMillis
        calendar.add(Calendar.MONTH, 1)
        val end = calendar.timeInMillis
        return start to end
    }

    fun formatPeriodLabel(
        referenceMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val calendar = Calendar.getInstance(timeZone).apply {
            timeInMillis = referenceMillis
        }
        val monthIndex = calendar.get(Calendar.MONTH).coerceIn(0, MONTH_NAMES.lastIndex)
        val year = calendar.get(Calendar.YEAR)
        return "${MONTH_NAMES[monthIndex]} de $year"
    }

    fun buildMonthlyReport(
        establishmentName: String?,
        transactions: List<TransactionEntity>,
        referenceMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        maxTopCategories: Int = DEFAULT_MAX_TOP_CATEGORIES
    ): MonthlyReportData {
        require(maxTopCategories >= 0) { "maxTopCategories deve ser não-negativo" }

        val (monthStart, monthEnd) = currentMonthBounds(referenceMillis, timeZone)
        val monthTransactions = transactions
            .filter { it.timestamp in monthStart until monthEnd }
            .sortedWith(compareByDescending<TransactionEntity> { it.timestamp }.thenBy { it.id })

        var totalIncome = ZERO_MONEY
        var totalExpense = ZERO_MONEY
        monthTransactions.forEach { tx ->
            when (tx.type) {
                TransactionType.INCOME -> totalIncome = totalIncome.add(tx.amount)
                TransactionType.EXPENSE -> totalExpense = totalExpense.add(tx.amount)
            }
        }
        totalIncome = totalIncome.setScale(2, RoundingMode.HALF_UP)
        totalExpense = totalExpense.setScale(2, RoundingMode.HALF_UP)
        val netBalance = totalIncome.subtract(totalExpense).setScale(2, RoundingMode.HALF_UP)

        val categoryAccumulator = linkedMapOf<String, MutableCategoryBucket>()
        monthTransactions
            .asSequence()
            .filter { it.type == TransactionType.EXPENSE }
            .forEach { tx ->
                val displayName = sanitizeSingleLine(tx.category)
                val key = displayName.lowercase(PT_BR_LOCALE)
                val bucket = categoryAccumulator.getOrPut(key) {
                    MutableCategoryBucket(displayName = displayName)
                }
                bucket.total = bucket.total.add(tx.amount)
                bucket.count += 1
            }

        val topExpenseCategories = categoryAccumulator.values
            .map { bucket ->
                val categoryTotal = bucket.total.setScale(2, RoundingMode.HALF_UP)
                val percentage = if (totalExpense.signum() > 0) {
                    categoryTotal
                        .multiply(HUNDRED)
                        .divide(totalExpense, 1, RoundingMode.HALF_UP)
                        .toDouble()
                } else {
                    0.0
                }
                CategoryExpenseBreakdown(
                    category = bucket.displayName,
                    total = categoryTotal,
                    percentage = percentage,
                    transactionCount = bucket.count
                )
            }
            .sortedWith(
                compareByDescending<CategoryExpenseBreakdown> { it.total }
                    .thenBy { it.category.lowercase(PT_BR_LOCALE) }
            )
            .take(maxTopCategories)

        val rowDateFormat = SimpleDateFormat("dd/MM/yyyy", PT_BR_LOCALE).apply {
            this.timeZone = timeZone
        }
        val reportTransactions = monthTransactions.map { tx ->
            MonthlyReportTransaction(
                dateFormatted = rowDateFormat.format(Date(tx.timestamp)),
                type = tx.type,
                category = sanitizeSingleLine(tx.category),
                description = sanitizeSingleLine(tx.description),
                amount = tx.amount.setScale(2, RoundingMode.HALF_UP),
                timestamp = tx.timestamp
            )
        }

        val resolvedName = establishmentName
            ?.let(::sanitizeSingleLine)
            ?.takeIf(String::isNotBlank)
            ?: DEFAULT_ESTABLISHMENT_NAME

        return MonthlyReportData(
            establishmentName = resolvedName,
            periodLabel = formatPeriodLabel(referenceMillis, timeZone),
            generatedAtMillis = referenceMillis,
            monthStartMillis = monthStart,
            monthEndMillis = monthEnd,
            totalIncome = totalIncome,
            totalExpense = totalExpense,
            netBalance = netBalance,
            topExpenseCategories = topExpenseCategories,
            transactions = reportTransactions
        )
    }

    fun formatCurrency(value: BigDecimal): String =
        NumberFormat.getCurrencyInstance(PT_BR_LOCALE).format(value)

    fun formatPercentage(percentage: Double): String =
        "${String.format(PT_BR_LOCALE, "%.1f", percentage)}%"

    fun formatGeneratedAt(
        millis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val dateFormat = SimpleDateFormat("dd/MM/yyyy 'às' HH:mm", PT_BR_LOCALE).apply {
            this.timeZone = timeZone
        }
        return dateFormat.format(Date(millis))
    }

    fun formatTransactionType(type: TransactionType): String = when (type) {
        TransactionType.INCOME -> "Entrada"
        TransactionType.EXPENSE -> "Saída"
    }

    private fun sanitizeSingleLine(raw: String): String =
        raw.trim().replace(WHITESPACE_REGEX, " ")

    private class MutableCategoryBucket(
        val displayName: String,
        var total: BigDecimal = ZERO_MONEY,
        var count: Int = 0
    )
}
