package br.com.comercio.domain.recurring

import br.com.comercio.data.model.RecurringFrequency
import br.com.comercio.data.model.RecurringTransactionEntity
import br.com.comercio.data.model.TransactionEntity
import java.util.Calendar
import java.util.Locale

object RecurringProjection {

    fun project(
        recurring: RecurringTransactionEntity,
        start: Long,
        end: Long,
        today: Calendar,
        excludedPeriodKeys: Set<String> = emptySet(),
        materializedPeriodKeys: Set<String> = emptySet()
    ): List<TransactionEntity> {
        val todayMidnight = Calendar.getInstance().apply {
            timeInMillis = today.timeInMillis
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val result = mutableListOf<TransactionEntity>()

        when (recurring.frequency) {
            RecurringFrequency.MONTHLY, RecurringFrequency.ANNUAL -> {
                val monthCursor = Calendar.getInstance().apply { timeInMillis = start }
                val month = monthCursor.get(Calendar.MONTH) + 1
                if (recurring.frequency == RecurringFrequency.ANNUAL &&
                    recurring.dueMonth != month
                ) return emptyList()

                val targetDay = minOf(
                    recurring.dueDay,
                    monthCursor.getActualMaximum(Calendar.DAY_OF_MONTH)
                )
                val occurrence = Calendar.getInstance().apply {
                    timeInMillis = start
                    set(Calendar.DAY_OF_MONTH, targetDay)
                    set(Calendar.HOUR_OF_DAY, 12)
                    set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                if (occurrence.timeInMillis !in start until end) return emptyList()
                if (occurrence.timeInMillis < todayMidnight.timeInMillis) return emptyList()

                val periodKey = periodKey(recurring.frequency, occurrence)
                val exclusionKey = "${recurring.id}|$periodKey"
                if (recurring.lastProcessedPeriodKey == periodKey ||
                    exclusionKey in excludedPeriodKeys ||
                    exclusionKey in materializedPeriodKeys
                ) {
                    return emptyList()
                }

                result += projectedTransaction(recurring, occurrence, periodKey)
            }

            RecurringFrequency.WEEKLY -> {
                val maxDays = Calendar.getInstance().apply { timeInMillis = start }
                    .getActualMaximum(Calendar.DAY_OF_MONTH)
                for (day in 1..maxDays) {
                    val occurrence = Calendar.getInstance().apply {
                        timeInMillis = start
                        set(Calendar.DAY_OF_MONTH, day)
                        set(Calendar.HOUR_OF_DAY, 12)
                        set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    if (occurrence.timeInMillis >= end) break
                    if (occurrence.get(Calendar.DAY_OF_WEEK) != recurring.dueDay) continue
                    if (occurrence.timeInMillis < todayMidnight.timeInMillis) continue
                    if (recurring.lastProcessedPeriodKey ==
                        periodKey(recurring.frequency, occurrence)
                    ) continue
                    val periodKey = periodKey(recurring.frequency, occurrence)
                    val recurringPeriodKey = "${recurring.id}|$periodKey"
                    if (recurringPeriodKey in excludedPeriodKeys ||
                        recurringPeriodKey in materializedPeriodKeys
                    ) continue
                    result += projectedTransaction(
                        recurring,
                        occurrence,
                        periodKey
                    )
                }
            }
        }
        return result
    }

    private fun projectedTransaction(
        recurring: RecurringTransactionEntity,
        occurrence: Calendar,
        periodKey: String
    ): TransactionEntity = TransactionEntity(
        id = "projected:${recurring.id}:${occurrence.timeInMillis}",
        type = recurring.type,
        amount = recurring.amount,
        category = recurring.category,
        timestamp = occurrence.timeInMillis,
        description = RecurringDescription.generated(recurring.name),
        recurringTransactionId = recurring.id,
        recurringPeriodKey = periodKey
    )

    private fun periodKey(frequency: RecurringFrequency, calendar: Calendar): String {
        val year = calendar.get(Calendar.YEAR)
        return when (frequency) {
            RecurringFrequency.MONTHLY ->
                String.format(Locale.US, "%04d-%02d", year, calendar.get(Calendar.MONTH) + 1)
            RecurringFrequency.WEEKLY ->
                String.format(Locale.US, "%04d-W%02d", year, calendar.get(Calendar.WEEK_OF_YEAR))
            RecurringFrequency.ANNUAL -> String.format(Locale.US, "%04d", year)
        }
    }
}
