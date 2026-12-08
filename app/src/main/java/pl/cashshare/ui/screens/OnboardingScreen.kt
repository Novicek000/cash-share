package pl.cashshare.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import pl.cashshare.R
import pl.cashshare.data.Money
import pl.cashshare.repository
import pl.cashshare.ui.components.SearchListDialog
import pl.cashshare.ui.components.countryItems
import pl.cashshare.ui.components.countryName
import pl.cashshare.ui.components.currencyItems
import pl.cashshare.ui.components.flagEmoji

@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val repo = LocalContext.current.repository
    val initial = repo.settings.current
    var country by rememberSaveable { mutableStateOf(initial.country) }
    var currency by rememberSaveable { mutableStateOf(initial.currency) }
    var pickCountry by remember { mutableStateOf(false) }
    var pickCurrency by remember { mutableStateOf(false) }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        repo.settings.setReminders(granted)
        onDone()
    }

    Column(
        modifier = Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(Modifier.height(32.dp))
        Box(
            modifier = Modifier.size(140.dp).clip(MaterialShapes.Cookie9Sided.toShape())
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Savings, null, Modifier.size(64.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Text(
            stringResource(R.string.welcome_title),
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.welcome_desc),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        ElevatedCard(shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.fillMaxWidth()) {
            ListItem(
                headlineContent = { Text(stringResource(R.string.country)) },
                supportingContent = { Text("${flagEmoji(country)}  ${countryName(country)}") },
                leadingContent = { Icon(Icons.Outlined.Public, null) },
                modifier = Modifier.padding(4.dp),
                trailingContent = { androidx.compose.material3.TextButton(onClick = { pickCountry = true }) { Text(stringResource(R.string.change)) } },
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.default_currency)) },
                supportingContent = { Text("$currency · ${Money.displayName(currency)}") },
                leadingContent = { Icon(Icons.Outlined.Payments, null) },
                modifier = Modifier.padding(4.dp),
                trailingContent = { androidx.compose.material3.TextButton(onClick = { pickCurrency = true }) { Text(stringResource(R.string.change)) } },
            )
        }
        Text(
            stringResource(R.string.onboarding_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                repo.settings.completeOnboarding(country, currency)
                if (Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS) else onDone()
            },
            modifier = Modifier.fillMaxWidth().height(56.dp).testTag("get_started"),
        ) { Text(stringResource(R.string.get_started), style = MaterialTheme.typography.titleMedium) }
    }

    if (pickCountry) {
        val items = remember { countryItems() }
        SearchListDialog(
            title = stringResource(R.string.country),
            items = items,
            selected = country,
            onDismiss = { pickCountry = false },
            onSelect = { code ->
                country = code
                Money.currencyForCountry(code)?.let { currency = it }
                pickCountry = false
            },
        )
    }
    if (pickCurrency) {
        val items = remember { currencyItems() }
        SearchListDialog(
            title = stringResource(R.string.default_currency),
            items = items,
            selected = currency,
            onDismiss = { pickCurrency = false },
            onSelect = { currency = it; pickCurrency = false },
        )
    }
}
