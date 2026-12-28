package br.com.comercio.presentation.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import br.com.comercio.MainActivity
import br.com.comercio.R
import br.com.comercio.data.local.preferences.AppSecurityPreferences

class ComercioWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val views = buildRemoteViews(context)
        appWidgetIds.forEach { appWidgetId ->
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }

    companion object {
        private const val REQUEST_CODE_OPEN_APP = 1001
        private const val REQUEST_CODE_OPEN_ADD = 1002
        private const val ACTION_WIDGET_OPEN_APP = "br.com.comercio.action.WIDGET_OPEN_APP"
        private const val ACTION_WIDGET_OPEN_ADD = "br.com.comercio.action.WIDGET_OPEN_ADD"

        private const val COLOR_TEXT_PRIMARY = 0xFFF4F6FF.toInt()
        private const val COLOR_TEXT_MUTED = 0xFF949EC4.toInt()
        private const val COLOR_INCOME = 0xFF4ADE80.toInt()
        private const val COLOR_EXPENSE = 0xFFFB7185.toInt()

        fun buildRemoteViews(context: Context): RemoteViews {
            val appContext = context.applicationContext
            val protectionEnabled = AppSecurityPreferences.isProtectionEnabled(appContext)
            val snapshot = WidgetSummaryStore.read(appContext)
            val display = WidgetSummaryFormatter.format(
                snapshot = snapshot,
                protectionEnabled = protectionEnabled
            )

            return RemoteViews(appContext.packageName, R.layout.widget_comercio_summary).apply {
                setTextViewText(R.id.widget_title, WidgetSummaryFormatter.currentMonthTitle())
                setTextViewText(R.id.widget_balance_value, display.balanceText)
                setTextViewText(R.id.widget_income_value, display.incomeText)
                setTextViewText(R.id.widget_expense_value, display.expenseText)
                setTextViewText(R.id.widget_updated_at, display.updatedLabel)

                setTextColor(
                    R.id.widget_balance_value,
                    if (!display.isMasked && display.isNegativeBalance) {
                        COLOR_EXPENSE
                    } else {
                        COLOR_TEXT_PRIMARY
                    }
                )
                setTextColor(
                    R.id.widget_income_value,
                    if (display.isMasked) COLOR_TEXT_MUTED else COLOR_INCOME
                )
                setTextColor(
                    R.id.widget_expense_value,
                    if (display.isMasked) COLOR_TEXT_MUTED else COLOR_EXPENSE
                )

                setOnClickPendingIntent(R.id.widget_root, createOpenAppPendingIntent(appContext))
                setOnClickPendingIntent(
                    R.id.widget_add_button,
                    createOpenAddPendingIntent(appContext)
                )
            }
        }

        private fun createOpenAppPendingIntent(context: Context): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                action = ACTION_WIDGET_OPEN_APP
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            return PendingIntent.getActivity(
                context,
                REQUEST_CODE_OPEN_APP,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun createOpenAddPendingIntent(context: Context): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                action = ACTION_WIDGET_OPEN_ADD
                putExtra(MainActivity.EXTRA_OPEN_ADD, true)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            return PendingIntent.getActivity(
                context,
                REQUEST_CODE_OPEN_ADD,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
