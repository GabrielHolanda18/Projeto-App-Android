package br.com.comercio.domain.recurring

import br.com.comercio.data.model.RecurringFrequency
import br.com.comercio.data.model.RecurringTransactionEntity
import br.com.comercio.data.model.RecurringTransactionVersionEntity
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
        materializedPeriodKeys: Set<String> = emptySet(),
        versions: List<RecurringTransactionVersionEntity> = emptyList()
    ): List<TransactionEntity> {
        val orderedVersions = versions
            .asSequence()
            .filter { it.recurringId == recurring.id }
            .sortedBy { it.effectiveAt }
            .toList()
        val configurations = if (orderedVersions.isEmpty()) {
            listOf(Long.MIN_VALUE to recurring)
        } else {
            orderedVersions.map { it.effectiveAt to it.asRecurring(recurring) }
        }
        val result = mutableListOf<TransactionEntity>()

        configurations.forEachIndexed { index, (effectiveAt, configuration) ->
            val segmentStart = maxOf(start, effectiveAt)
            val segmentEnd = minOf(
                end,
                configurations.getOrNull(index + 1)?.first ?: Long.MAX_VALUE
            )
            if (segmentStart >= segmentEnd) return@forEachIndexed
            generateOccurrences(configuration, segmentStart, segmentEnd, today).forEach { occurrence ->
                val periodKey = periodKey(configuration.frequency, occurrence)
                val recurringPeriodKey = "${recurring.id}|$periodKey"
                if (recurring.lastProcessedPeriodKey == periodKey ||
                    recurringPeriodKey in excludedPeriodKeys ||
                    recurringPeriodKey in materializedPeriodKeys
                ) {
                    return@forEach
                }
                result += projectedTransaction(configuration, occurrence, periodKey)
            }
        }
        return result.distinctBy { it.id }
    }

    private fun generateOccurrences(
        recurring: RecurringTransactionEntity,
        start: Long,
        end: Long,
        today: Calendar
    ): List<Calendar> {
        val todayMidnight = Calendar.getInstance().apply {
            timeInMillis = today.timeInMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val result = mutableListOf<Calendar>()
        when (recurring.frequency) {
            RecurringFrequency.MONTHLY, RecurringFrequency.ANNUAL -> {
                val cursor = Calendar.getInstance().apply {
                    timeInMillis = start
                    set(Calendar.DAY_OF_MONTH, 1)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                while (cursor.timeInMillis < end) {
                    val month = cursor.get(Calendar.MONTH) + 1
                    if (recurring.frequency != RecurringFrequency.ANNUAL || recurring.dueMonth == month) {
                        val occurrence = occurrenceInMonth(cursor, recurring.dueDay)
                        if (occurrence.timeInMillis in start until end &&
                            occurrence.timeInMillis >= todayMidnight.timeInMillis
                        ) {
                            result += occurrence
                        }
                    }
                    cursor.add(Calendar.MONTH, 1)
                }
            }

            RecurringFrequency.WEEKLY -> {
                val cursor = Calendar.getInstance().apply {
                    timeInMillis = start
                    set(Calendar.HOUR_OF_DAY, 12)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                while (cursor.timeInMillis < end) {
                    if (cursor.get(Calendar.DAY_OF_WEEK) == recurring.dueDay &&
                        cursor.timeInMillis >= todayMidnight.timeInMillis
                    ) {
                        result += cursor.clone() as Calendar
                    }
                    cursor.add(Calendar.DAY_OF_MONTH, 1)
                }
            }
        }
        return result
    }

    private fun occurrenceInMonth(month: Calendar, dueDay: Int): Calendar =
        Calendar.getInstance().apply {
            timeInMillis = month.timeInMillis
            set(Calendar.DAY_OF_MONTH, minOf(dueDay, getActualMaximum(Calendar.DAY_OF_MONTH)))
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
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
