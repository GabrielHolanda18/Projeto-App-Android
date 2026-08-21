package br.com.comercio

import android.app.Application
import br.com.comercio.background.RecurringScheduler

class ComercioApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        RecurringScheduler.scheduleDaily(this)
        RecurringScheduler.scheduleCatchUp(this)
    }
}
