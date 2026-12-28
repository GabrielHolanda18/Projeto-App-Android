package br.com.comercio.presentation.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import br.com.comercio.data.local.preferences.AppSecurityPreferences
import java.math.BigDecimal
import java.util.Calendar
import java.util.TimeZone

object WidgetUpdater {

    fun updateSummary(
        context: Context,
        balance: BigDecimal,
        income: BigDecimal,
        expense: BigDecimal,
        privacyEnabled: Boolean = WidgetSummaryStore.isPrivacyEnabled(context),
        protectionEnabled: Boolean = AppSecurityPreferences.isProtectionEnabled(context),
        updatedAtMillis: Long = System.currentTimeMillis()
    ) {
        val appContext = context.applicationContext
        WidgetSummaryStore.save(
            context = appContext,
            snapshot = WidgetSummarySnapshot(
                balance = balance,
                income = income,
                expense = expense,
                privacyEnabled = privacyEnabled,
                updatedAtMillis = updatedAtMillis
            ),
            protectionEnabled = protectionEnabled
        )
        requestUpdate(appContext)
    }

    fun updatePrivacy(context: Context, privacyEnabled: Boolean) {
        val appContext = context.applicationContext
        WidgetSummaryStore.setPrivacyEnabled(appContext, privacyEnabled)
        requestUpdate(appContext)
    }

    fun onProtectionChanged(context: Context, protectionEnabled: Boolean) {
        val appContext = context.applicationContext
        if (protectionEnabled) {
            WidgetSummaryStore.clearFinancialValues(appContext)
        }
        requestUpdate(appContext)
    }

    fun requestUpdate(context: Context) {
        val appContext = context.applicationContext
        val appWidgetManager = AppWidgetManager.getInstance(appContext) ?: return
        val componentName = ComponentName(appContext, ComercioWidgetProvider::class.java)
        val appWidgetIds = appWidgetManager.getAppWidgetIds(componentName)
        if (appWidgetIds.isEmpty()) return

        val updateIntent = Intent(appContext, ComercioWidgetProvider::class.java).apply {
            action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, appWidgetIds)
        }
        appContext.sendBroadcast(updateIntent)
    }

    fun currentMonthBounds(
        referenceMillis: Long = System.currentTimeMillis(),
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
        return start to calendar.timeInMillis
    }
}
