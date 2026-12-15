package pl.cashshare.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import androidx.core.content.IntentCompat

/** Receives the result of the in-app PackageInstaller session. */
class InstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                Updates.setStatus(if (confirm != null) UpdateStatus.NeedsConfirmation(confirm) else UpdateStatus.Failed)
            }
            // On success the app process is replaced; nothing else to do.
            PackageInstaller.STATUS_SUCCESS -> Updates.setStatus(UpdateStatus.Idle)
            else -> Updates.setStatus(UpdateStatus.Failed)
        }
    }
}
