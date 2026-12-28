package br.com.comercio.presentation.ui.features.recurring

import br.com.comercio.data.model.RecurringFrequency
import br.com.comercio.data.model.RecurringTransactionEntity
import br.com.comercio.data.model.TransactionType
import br.com.comercio.domain.recurring.RecurringDescription
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Calendar
import kotlin.math.roundToInt

data class RecurringNextDue(
    val name: String,
    val dueAtMillis: Long,
    val daysUntil: Int
)

data class RecurringSummary(
    val monthlyExpense: BigDecimal,
    val monthlyIncome: BigDecimal,
    val activeCount: Int,
    val pausedCount: Int,
    val nextDue: RecurringNextDue?
) {
    companion object {
        private const val PRECISION = 10
        private const val DAY_MILLIS = 86_400_000.0
        private val WEEKS_PER_YEAR = BigDecimal(52)
        private val MONTHS_PER_YEAR = BigDecimal(12)

        fun from(
            items: List<RecurringTransactionEntity>,
            today: Calendar = Calendar.getInstance()
        ): RecurringSummary {
            val active = items.filter { it.active }
            val start = startOfDay(today)
            val next = active
                .map { item -> item to nextDueDate(item, start) }
                .minByOrNull { (_, due) -> due.timeInMillis }

            return RecurringSummary(
                monthlyExpense = monthlyTotal(active, TransactionType.EXPENSE),
                monthlyIncome = monthlyTotal(active, TransactionType.INCOME),
                activeCount = active.size,
                pausedCount = items.size - active.size,
                nextDue = next?.let { (item, due) ->
                    RecurringNextDue(
                        name = RecurringDescription.withoutAutomaticSuffix(item.name),
                        dueAtMillis = due.timeInMillis,
                        daysUntil = ((due.timeInMillis - start.timeInMillis) / DAY_MILLIS).roundToInt()
                    )
                }
            )
        }

        private fun monthlyTotal(
            items: List<RecurringTransactionEntity>,
            type: TransactionType
        ): BigDecimal = items
            .filter { it.type == type }
            .fold(BigDecimal.ZERO) { total, item -> total + monthlyAmount(item) }
            .setScale(2, RoundingMode.HALF_UP)

        private fun monthlyAmount(item: RecurringTransactionEntity): BigDecimal = when (item.frequency) {
            RecurringFrequency.MONTHLY -> item.amount
            RecurringFrequency.WEEKLY ->
                item.amount.multiply(WEEKS_PER_YEAR).divide(MONTHS_PER_YEAR, PRECISION, RoundingMode.HALF_UP)
            RecurringFrequency.ANNUAL ->
                item.amount.divide(MONTHS_PER_YEAR, PRECISION, RoundingMode.HALF_UP)
        }

        private fun nextDueDate(item: RecurringTransactionEntity, start: Calendar): Calendar {
            val due = start.clone() as Calendar
            when (item.frequency) {
                RecurringFrequency.WEEKLY -> {
                    val offset = ((item.dueDay - due.get(Calendar.DAY_OF_WEEK)) % 7 + 7) % 7
                    due.add(Calendar.DAY_OF_MONTH, offset)
                }
                RecurringFrequency.MONTHLY -> {
                    setClampedDay(due, item.dueDay)
                    if (due.before(start)) {
                        due.set(Calendar.DAY_OF_MONTH, 1)
                        due.add(Calendar.MONTH, 1)
                        setClampedDay(due, item.dueDay)
                    }
                }
                RecurringFrequency.ANNUAL -> {
                    val month = (item.dueMonth ?: 1) - 1
                    due.set(Calendar.DAY_OF_MONTH, 1)
                    due.set(Calendar.MONTH, month)
                    setClampedDay(due, item.dueDay)
                    if (due.before(start)) {
                        due.set(Calendar.DAY_OF_MONTH, 1)
                        due.add(Calendar.YEAR, 1)
                        due.set(Calendar.MONTH, month)
                        setClampedDay(due, item.dueDay)
                    }
                }
            }
            return due
        }

        private fun setClampedDay(calendar: Calendar, dueDay: Int) {
            calendar.set(Calendar.DAY_OF_MONTH, minOf(dueDay, calendar.getActualMaximum(Calendar.DAY_OF_MONTH)))
        }

        private fun startOfDay(source: Calendar): Calendar = (source.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }
}
