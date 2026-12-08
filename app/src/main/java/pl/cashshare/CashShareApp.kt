package pl.cashshare

import android.app.Application
import android.content.Context
import pl.cashshare.data.AppDatabase
import pl.cashshare.data.Repository
import pl.cashshare.data.SettingsStore
import pl.cashshare.work.CacheCleanupWorker
import pl.cashshare.work.Notifications
import pl.cashshare.work.ReminderWorker

class CashShareApp : Application() {
    lateinit var repository: Repository
        private set

    override fun onCreate() {
        super.onCreate()
        repository = Repository(this, AppDatabase.get(this), SettingsStore(this))
        Notifications.createChannel(this)
        ReminderWorker.schedule(this)
        CacheCleanupWorker.schedule(this)
    }
}

val Context.repository: Repository get() = (applicationContext as CashShareApp).repository
