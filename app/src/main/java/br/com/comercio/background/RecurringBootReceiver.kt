package br.com.comercio.background

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class RecurringBootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in setOf(Intent.ACTION_BOOT_COMPLETED, "android.intent.action.QUICKBOOT_POWERON")) {
            return
        }
        RecurringScheduler.scheduleDaily(context)
        RecurringScheduler.scheduleCatchUp(context)
    }
}
