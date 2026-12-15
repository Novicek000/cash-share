package pl.cashshare

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pl.cashshare.data.Direction
import pl.cashshare.ui.AppRoot
import pl.cashshare.ui.screens.LockScreen
import pl.cashshare.ui.theme.CashShareTheme
import pl.cashshare.ui.theme.LocalDarkTheme

class MainActivity : FragmentActivity() {
    private val openDebt = mutableLongStateOf(0L)
    private val openAdd = mutableIntStateOf(NO_ADD)
    private val locked = mutableStateOf(false)
    private var stoppedAt = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        locked.value = repository.settings.current.lockEnabled &&
            (savedInstanceState?.getBoolean(KEY_UNLOCKED) != true)
        handleIntent(intent)
        setContent {
            val settings by repository.settings.state.collectAsStateWithLifecycle()
            CashShareTheme(themeMode = settings.themeMode) {
                val dark = LocalDarkTheme.current
                LaunchedEffect(dark) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                        navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                    )
                }
                if (locked.value && settings.lockEnabled) {
                    LockScreen(onUnlocked = { locked.value = false })
                } else {
                    androidx.compose.foundation.layout.Box {
                        AppRoot(
                            openDebtId = openDebt.longValue,
                            onDebtOpened = { openDebt.longValue = 0L },
                            openAddDirection = openAdd.intValue,
                            onAddOpened = { openAdd.intValue = NO_ADD },
                        )
                        pl.cashshare.ui.screens.UpdateOverlay()
                    }
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_UNLOCKED, !locked.value)
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) stoppedAt = SystemClock.elapsedRealtime()
    }

    override fun onStart() {
        super.onStart()
        if (stoppedAt > 0 && repository.settings.current.lockEnabled &&
            SystemClock.elapsedRealtime() - stoppedAt > pl.cashshare.util.AppLock.RELOCK_AFTER_MS
        ) {
            locked.value = true
        }
        stoppedAt = 0L
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val id = intent?.getLongExtra(EXTRA_DEBT_ID, 0L) ?: 0L
        if (id > 0) openDebt.longValue = id
        if (intent?.getBooleanExtra(EXTRA_SHOW_UPDATE, false) == true) {
            pl.cashshare.util.Updates.load(this)
            pl.cashshare.util.Updates.openScreen()
        }
        when (intent?.action) {
            ACTION_ADD_I_OWE -> openAdd.intValue = Direction.I_OWE
            ACTION_ADD_OWED -> openAdd.intValue = Direction.OWED_TO_ME
        }
    }

    companion object {
        const val EXTRA_DEBT_ID = "debt_id"
        const val EXTRA_SHOW_UPDATE = "show_update"
        const val ACTION_ADD_I_OWE = "pl.cashshare.action.ADD_I_OWE"
        const val ACTION_ADD_OWED = "pl.cashshare.action.ADD_OWED"
        const val NO_ADD = -2
        private const val KEY_UNLOCKED = "unlocked"
    }
}
