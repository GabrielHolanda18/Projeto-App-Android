package br.com.comercio.presentation.ui.common

import java.util.Calendar

enum class TimePeriod {

    ALL,
    TODAY,
    THIS_WEEK,
    THIS_MONTH,
    THIS_YEAR;

    fun bounds(referenceMillis: Long): Pair<Long, Long> {
        require(this != ALL) { "ALL não possui limites de tempo" }
        val calendar = Calendar.getInstance().apply {
            timeInMillis = referenceMillis
            firstDayOfWeek = Calendar.MONDAY
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return when (this) {
            TODAY -> {
                val start = calendar.timeInMillis
                calendar.add(Calendar.DAY_OF_YEAR, 1)
                start to calendar.timeInMillis
            }
            THIS_WEEK -> {
                val offset = (calendar.get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY + 7) % 7
                calendar.add(Calendar.DAY_OF_YEAR, -offset)
                val start = calendar.timeInMillis
                calendar.add(Calendar.DAY_OF_YEAR, 7)
                start to calendar.timeInMillis
            }
            THIS_MONTH -> {
                calendar.set(Calendar.DAY_OF_MONTH, 1)
                val start = calendar.timeInMillis
                calendar.add(Calendar.MONTH, 1)
                start to calendar.timeInMillis
            }
            THIS_YEAR -> {
                calendar.set(Calendar.DAY_OF_YEAR, 1)
                val start = calendar.timeInMillis
                calendar.add(Calendar.YEAR, 1)
                start to calendar.timeInMillis
            }
            ALL -> error("ALL não possui limites de tempo")
        }
    }
}