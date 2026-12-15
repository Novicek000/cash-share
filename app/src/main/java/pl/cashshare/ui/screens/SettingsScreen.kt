package pl.cashshare.ui.screens

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import kotlinx.coroutines.Dispatchers
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import pl.cashshare.util.AppLock
import pl.cashshare.util.findActivity
import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material.icons.outlined.SystemUpdate
import pl.cashshare.util.Updates
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import pl.cashshare.BuildConfigInfo
import pl.cashshare.R
import pl.cashshare.data.Money
import pl.cashshare.repository
import pl.cashshare.ui.components.SearchListDialog
import pl.cashshare.ui.components.SectionTitle
import pl.cashshare.ui.components.countryItems
import pl.cashshare.ui.components.countryName
import pl.cashshare.ui.components.currencyItems
import pl.cashshare.ui.components.flagEmoji
import pl.cashshare.work.ReminderWorker
import java.time.LocalDate

@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    val repo = context.repository
    val settings by repo.settings.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    var pickCountry by remember { mutableStateOf(false) }
    var pickCurrency by remember { mutableStateOf(false) }
    var pendingImport by remember { mutableStateOf<Uri?>(null) }
    var pickTime by remember { mutableStateOf(false) }
    val timeFmt = remember { java.time.format.DateTimeFormatter.ofLocalizedTime(java.time.format.FormatStyle.SHORT) }

    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        repo.settings.setReminders(granted)
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch(Dispatchers.Main.immediate) {
            val ok = runCatching { repo.exportTo(uri) }.isSuccess
            Toast.makeText(context, if (ok) R.string.export_done else R.string.export_failed, Toast.LENGTH_SHORT).show()
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) pendingImport = uri
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text(stringResource(R.string.nav_settings), fontWeight = FontWeight.Bold) },
                scrollBehavior = scroll,
            )
        },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 24.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item { SectionTitle(stringResource(R.string.settings_region)) }
            item {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.country)) },
                    supportingContent = { Text("${flagEmoji(settings.country)}  ${countryName(settings.country)}") },
                    leadingContent = { Icon(Icons.Outlined.Public, null) },
                    modifier = Modifier.clickable { pickCountry = true },
                )
            }
            item {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.default_currency)) },
                    supportingContent = { Text("${settings.currency} · ${Money.displayName(settings.currency)}") },
                    leadingContent = { Icon(Icons.Outlined.Payments, null) },
                    modifier = Modifier.clickable { pickCurrency = true },
                )
            }
            item {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.language)) },
                    supportingContent = { Text(stringResource(R.string.language_desc)) },
                    leadingContent = { Icon(Icons.Outlined.Language, null) },
                    modifier = Modifier.clickable {
                        val intent = if (Build.VERSION.SDK_INT >= 33) {
                            Intent(Settings.ACTION_APP_LOCALE_SETTINGS, Uri.fromParts("package", context.packageName, null))
                        } else {
                            Intent(Settings.ACTION_LOCALE_SETTINGS)
                        }
                        runCatching { context.startActivity(intent) }
                    },
                )
            }
            item { SectionTitle(stringResource(R.string.settings_appearance)) }
            item {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.theme)) },
                    leadingContent = { Icon(Icons.Outlined.Palette, null) },
                )
            }
            item { ThemePicker(settings.themeMode) { repo.settings.setThemeMode(it) } }
            item { SectionTitle(stringResource(R.string.settings_security)) }
            item {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.app_lock)) },
                    supportingContent = { Text(stringResource(R.string.app_lock_desc)) },
                    leadingContent = { Icon(Icons.Outlined.Fingerprint, null) },
                    trailingContent = {
                        Switch(
                            checked = settings.lockEnabled,
                            onCheckedChange = { on ->
                                val activity = context.findActivity()
                                when {
                                    !on -> repo.settings.setLock(false)
                                    activity == null || !AppLock.available(context) ->
                                        Toast.makeText(context, R.string.app_lock_unavailable, Toast.LENGTH_LONG).show()
                                    else -> AppLock.prompt(
                                        activity,
                                        context.getString(R.string.app_lock),
                                        context.getString(R.string.unlock_desc),
                                        onSuccess = { repo.settings.setLock(true) },
                                    )
                                }
                            },
                        )
                    },
                )
            }
            item { SectionTitle(stringResource(R.string.settings_reminders)) }
            item {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.reminders)) },
                    supportingContent = { Text(stringResource(R.string.reminders_desc)) },
                    leadingContent = { Icon(Icons.Outlined.Notifications, null) },
                    trailingContent = {
                        Switch(
                            checked = settings.remindersEnabled,
                            onCheckedChange = { on ->
                                if (on && Build.VERSION.SDK_INT >= 33) {
                                    notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    repo.settings.setReminders(on)
                                }
                                if (on) ReminderWorker.runNow(context)
                            },
                        )
                    },
                )
            }
            item {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.reminder_time)) },
                    supportingContent = {
                        Text(java.time.LocalTime.of(settings.reminderHour, settings.reminderMinute).format(timeFmt))
                    },
                    leadingContent = { Icon(Icons.Outlined.Schedule, null) },
                    modifier = Modifier.clickable(enabled = settings.remindersEnabled) { pickTime = true },
                )
            }
            item { SectionTitle(stringResource(R.string.settings_backup)) }
            item {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.export_json)) },
                    supportingContent = { Text(stringResource(R.string.export_json_desc)) },
                    leadingContent = { Icon(Icons.Outlined.Upload, null) },
                    modifier = Modifier.clickable { exportLauncher.launch("cash-share-${LocalDate.now()}.json") },
                )
            }
            item {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.import_json)) },
                    supportingContent = { Text(stringResource(R.string.import_json_desc)) },
                    leadingContent = { Icon(Icons.Outlined.Download, null) },
                    modifier = Modifier.clickable { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                )
            }
            item { SectionTitle(stringResource(R.string.settings_about)) }
            item {
                val update by Updates.available.collectAsStateWithLifecycle()
                var checking by remember { mutableStateOf(false) }
                ListItem(
                    headlineContent = { Text(stringResource(R.string.check_updates)) },
                    supportingContent = {
                        Text(
                            when {
                                checking -> stringResource(R.string.checking)
                                update != null -> stringResource(R.string.update_available_title, update!!.version)
                                else -> stringResource(R.string.check_updates_desc)
                            },
                        )
                    },
                    leadingContent = { Icon(Icons.Outlined.SystemUpdate, null) },
                    modifier = Modifier.clickable {
                        if (update != null) {
                            Updates.openScreen()
                        } else if (!checking) {
                            checking = true
                            scope.launch(Dispatchers.Main.immediate) {
                                val found = Updates.check(context, force = true)
                                checking = false
                                if (found == null) {
                                    Toast.makeText(context, R.string.up_to_date, Toast.LENGTH_SHORT).show()
                                } else {
                                    Updates.openScreen()
                                }
                            }
                        }
                    },
                )
            }
            item {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.app_name)) },
                    supportingContent = { Text(stringResource(R.string.version, BuildConfigInfo.versionName(context))) },
                    leadingContent = { Icon(Icons.Outlined.Info, null) },
                )
            }
        }
    }

    if (pickTime) {
        val state = rememberTimePickerState(
            initialHour = settings.reminderHour,
            initialMinute = settings.reminderMinute,
            is24Hour = android.text.format.DateFormat.is24HourFormat(context),
        )
        AlertDialog(
            onDismissRequest = { pickTime = false },
            title = { Text(stringResource(R.string.reminder_time)) },
            text = { TimePicker(state = state) },
            confirmButton = {
                TextButton(onClick = {
                    pickTime = false
                    repo.settings.setReminderTime(state.hour, state.minute)
                    ReminderWorker.schedule(context, replace = true)
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { pickTime = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    if (pickCountry) {
        val items = remember { countryItems() }
        SearchListDialog(
            title = stringResource(R.string.country),
            items = items,
            selected = settings.country,
            onDismiss = { pickCountry = false },
            onSelect = { code ->
                repo.settings.setCountry(code)
                Money.currencyForCountry(code)?.let { repo.settings.setCurrency(it) }
                pickCountry = false
                scope.launch(Dispatchers.Main.immediate) { repo.refreshWidgets() }
            },
        )
    }
    if (pickCurrency) {
        val items = remember { currencyItems() }
        SearchListDialog(
            title = stringResource(R.string.default_currency),
            items = items,
            selected = settings.currency,
            onDismiss = { pickCurrency = false },
            onSelect = {
                repo.settings.setCurrency(it)
                pickCurrency = false
                scope.launch(Dispatchers.Main.immediate) { repo.refreshWidgets() }
            },
        )
    }
    pendingImport?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            icon = { Icon(Icons.Outlined.Download, null) },
            title = { Text(stringResource(R.string.import_json)) },
            text = { Text(stringResource(R.string.import_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    pendingImport = null
                    scope.launch(Dispatchers.Main.immediate) {
                        val result = runCatching { repo.importFrom(uri) }
                        val msg = result.fold(
                            onSuccess = { context.getString(R.string.import_done, it) },
                            onFailure = { context.getString(R.string.import_failed) },
                        )
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    }
                }) { Text(stringResource(R.string.restore)) }
            },
            dismissButton = { TextButton(onClick = { pendingImport = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}


/** Theme choice: full-width connected toggle buttons (icon above label) so no label is cut off. */
@Composable
fun ThemePicker(themeMode: Int, onPick: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(androidx.compose.material3.ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        val modes = listOf(
            Triple(0, R.string.theme_system, Icons.Outlined.BrightnessAuto),
            Triple(1, R.string.theme_light, Icons.Outlined.LightMode),
            Triple(2, R.string.theme_dark, Icons.Outlined.DarkMode),
        )
        modes.forEachIndexed { i, (mode, label, icon) ->
            androidx.compose.material3.ToggleButton(
                checked = themeMode == mode,
                onCheckedChange = { onPick(mode) },
                shapes = when (i) {
                    0 -> androidx.compose.material3.ButtonGroupDefaults.connectedLeadingButtonShapes()
                    modes.lastIndex -> androidx.compose.material3.ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> androidx.compose.material3.ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
                modifier = Modifier.weight(1f).heightIn(min = 72.dp).semantics { role = Role.RadioButton }
                    .testTag("theme_$mode"),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(icon, null)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(label),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
