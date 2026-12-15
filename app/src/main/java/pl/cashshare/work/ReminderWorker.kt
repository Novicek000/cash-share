package pl.cashshare.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import pl.cashshare.R
import pl.cashshare.data.Direction
import pl.cashshare.data.Money
import pl.cashshare.data.isSettled
import pl.cashshare.data.currentPayDeadline
import pl.cashshare.data.firstCharge
import pl.cashshare.data.hasEnded
import pl.cashshare.data.periods
import pl.cashshare.data.remaining
import pl.cashshare.data.toDwr
import pl.cashshare.data.toLocalDate
import pl.cashshare.data.today
import pl.cashshare.repository
import pl.cashshare.util.Updates
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val repo = ctx.repository
        repo.refreshWidgets()
        Updates.check(ctx)?.let { info ->
            val apk = Updates.download(ctx, info)
            if (Updates.shouldNotify(ctx, info.version)) {
                Notifications.showUpdate(ctx, info, apk)
            }
        }
        if (!repo.settings.current.remindersEnabled) return Result.success()
        val now = today()
        val tomorrow = now.plusDays(1)
        for (full in repo.allDebtsOnce()) {
            val dwr = full.toDwr()
            val debt = full.debt
            if (dwr.isSettled) continue
            val amount = Money.format(dwr.remaining, debt.currency)
            val owe = debt.direction == Direction.I_OWE
            val due = debt.dueDate?.toLocalDate() ?: debt.currentPayDeadline(now)
            if (due != null && dwr.remaining > 0) {
                val key = when (due) {
                    tomorrow -> "due1:${debt.id}:$due"
                    now -> "due0:${debt.id}:$due"
                    else -> null
                }
                if (key != null && repo.settings.markNotified(key)) {
                    val title = ctx.getString(if (due == now) R.string.notif_due_today else R.string.notif_due_tomorrow)
                    val text = ctx.getString(
                        if (owe) R.string.notif_text_i_owe else R.string.notif_text_owed,
                        full.person.name, amount, debt.title,
                    )
                    Notifications.show(ctx, (debt.id * 10 + if (due == now) 1 else 0).toInt(), title, text, debt.id)
                }
            }
            if (debt.monthly && !debt.hasEnded(now)) {
                val start = debt.firstCharge()
                val p = debt.periods(now)
                val lastCharge = start.plusMonths(p - 1)
                if (p > 1 && lastCharge == now) {
                    val key = "month:${debt.id}:$now"
                    if (repo.settings.markNotified(key)) {
                        val text = ctx.getString(
                            if (owe) R.string.notif_text_i_owe else R.string.notif_text_owed,
                            full.person.name, amount, debt.title,
                        )
                        Notifications.show(ctx, (debt.id * 10 + 2).toInt(), ctx.getString(R.string.notif_new_instalment), text, debt.id)
                    }
                }
            }
        }
        return Result.success()
    }

    companion object {
        private const val NAME = "daily-reminders"

        /** Schedules the daily run at the time chosen in Settings. [replace] re-plans after the time was changed. */
        fun schedule(context: Context, replace: Boolean = false) {
            val s = context.repository.settings.current
            val now = LocalDateTime.now()
            var next = now.toLocalDate().atTime(s.reminderHour, s.reminderMinute)
            if (!next.isAfter(now)) next = next.plusDays(1)
            val delay = Duration.between(now, next).toMinutes()
            val request = PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS)
                .setInitialDelay(delay, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(
                    NAME,
                    if (replace) ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE else ExistingPeriodicWorkPolicy.KEEP,
                    request,
                )
        }

        fun runNow(context: Context) {
            WorkManager.getInstance(context).enqueue(
                androidx.work.OneTimeWorkRequestBuilder<ReminderWorker>().build(),
            )
        }
    }
}
