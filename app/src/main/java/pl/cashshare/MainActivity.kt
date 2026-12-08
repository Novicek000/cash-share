package pl.cashshare

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableLongStateOf
import pl.cashshare.ui.AppRoot
import pl.cashshare.ui.theme.CashShareTheme

class MainActivity : ComponentActivity() {
    private val openDebt = mutableLongStateOf(0L)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        handleIntent(intent)
        setContent {
            CashShareTheme {
                AppRoot(openDebtId = openDebt.longValue, onDebtOpened = { openDebt.longValue = 0L })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val id = intent?.getLongExtra(EXTRA_DEBT_ID, 0L) ?: 0L
        if (id > 0) openDebt.longValue = id
    }

    companion object {
        const val EXTRA_DEBT_ID = "debt_id"
    }
}
