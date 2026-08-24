package br.com.comercio.presentation.ui.common

import java.util.Calendar

enum class MonthPeriod {

    JAN, FEV, MAR, ABR, MAI, JUN,
    JUL, AGO, SET, OUT, NOV, DEZ,
    GERAL;

    fun bounds(referenceMillis: Long): Pair<Long, Long>? {
        if (this == GERAL) return null
        val calendar = Calendar.getInstance().apply {
            timeInMillis = referenceMillis
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.MONTH, ordinal)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val start = calendar.timeInMillis
        calendar.add(Calendar.MONTH, 1)
        return start to calendar.timeInMillis
    }
}
