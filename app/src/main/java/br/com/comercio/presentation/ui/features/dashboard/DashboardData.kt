package br.com.comercio.presentation.ui.features.dashboard

import br.com.comercio.data.local.database.dao.PeriodSummary

data class DashboardData(
    val today: PeriodSummary?,
    val thisMonth: PeriodSummary?,
    val thisYear: PeriodSummary?
)