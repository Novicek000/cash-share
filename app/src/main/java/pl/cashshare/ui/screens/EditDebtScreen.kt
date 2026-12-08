package pl.cashshare.ui.screens

import android.app.Activity
import android.content.Intent
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import pl.cashshare.R
import pl.cashshare.data.Debt
import pl.cashshare.data.Direction
import pl.cashshare.data.Money
import pl.cashshare.data.Person
import pl.cashshare.data.toEpochMillis
import pl.cashshare.data.toLocalDate
import pl.cashshare.repository
import pl.cashshare.ui.components.Avatar
import pl.cashshare.ui.components.DatePickerModal
import pl.cashshare.ui.components.SearchListDialog
import pl.cashshare.ui.components.currencyItems
import pl.cashshare.util.Contacts
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun EditDebtScreen(debtId: Long, initialPersonId: Long, initialDirection: Int, onBack: () -> Unit) {
    val context = LocalContext.current
    val repo = context.repository
    val scope = rememberCoroutineScope()
    val people by repo.people.collectAsStateWithLifecycle(initialValue = emptyList())
    val settings = repo.settings.current
    val fmt = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM) }

    var loaded by rememberSaveable { mutableStateOf(debtId == 0L) }
    var existing by remember { mutableStateOf<Debt?>(null) }
    var personId by rememberSaveable { mutableLongStateOf(initialPersonId) }
    var personName by rememberSaveable { mutableStateOf("") }
    var personPhone by rememberSaveable { mutableStateOf<String?>(null) }
    var personAvatar by rememberSaveable { mutableStateOf<String?>(null) }
    var direction by rememberSaveable { mutableIntStateOf(if (initialDirection >= 0) initialDirection else Direction.I_OWE) }
    var title by rememberSaveable { mutableStateOf("") }
    var amountText by rememberSaveable { mutableStateOf("") }
    var currency by rememberSaveable { mutableStateOf(settings.currency) }
    var monthly by rememberSaveable { mutableStateOf(false) }
    var startDate by rememberSaveable { mutableStateOf(LocalDate.now().toEpochDay()) }
    var dueDate by rememberSaveable { mutableStateOf<Long?>(null) }
    var note by rememberSaveable { mutableStateOf("") }

    var pickCurrency by remember { mutableStateOf(false) }
    var pickDue by remember { mutableStateOf(false) }
    var pickStart by remember { mutableStateOf(false) }
    var peopleMenu by remember { mutableStateOf(false) }

    LaunchedEffect(debtId) {
        if (debtId != 0L && existing == null) {
            val d = repo.debtOnce(debtId) ?: return@LaunchedEffect
            existing = d
            if (!loaded) {
                personId = d.personId
                direction = d.direction
                title = d.title
                amountText = Money.toInput(d.amountMinor)
                currency = d.currency
                monthly = d.monthly
                startDate = d.startDate.toLocalDate().toEpochDay()
                dueDate = d.dueDate?.toLocalDate()?.toEpochDay()
                note = d.note
                loaded = true
            }
        }
    }
    LaunchedEffect(personId, people) {
        if (personId != 0L) people.firstOrNull { it.id == personId }?.let { personName = it.name }
    }

    val contactPicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val uri = res.data?.data
        if (res.resultCode == Activity.RESULT_OK && uri != null) {
            scope.launch {
                Contacts.read(context, uri)?.let { c ->
                    val match = people.firstOrNull { it.name.equals(c.name, ignoreCase = true) }
                    if (match != null) {
                        personId = match.id
                        personName = match.name
                    } else {
                        personId = 0L
                        personName = c.name
                        personPhone = c.phone
                        personAvatar = c.avatarPath
                    }
                }
            }
        }
    }

    val amount = Money.parse(amountText)
    val valid = personName.isNotBlank() && title.isNotBlank() && amount != null && amount > 0

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (debtId == 0L) R.string.new_debt else R.string.edit_debt)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.Close, stringResource(R.string.cancel)) } },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = direction == Direction.I_OWE,
                    onClick = { direction = Direction.I_OWE },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                    icon = { Icon(Icons.Default.ArrowUpward, null) },
                ) { Text(stringResource(R.string.tab_i_owe)) }
                SegmentedButton(
                    selected = direction == Direction.OWED_TO_ME,
                    onClick = { direction = Direction.OWED_TO_ME },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                    icon = { Icon(Icons.Default.ArrowDownward, null) },
                ) { Text(stringResource(R.string.tab_owed_to_me)) }
            }

            // Person
            if (initialPersonId != 0L || (debtId != 0L && personId != 0L)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val p = people.firstOrNull { it.id == personId }
                    Avatar(personName, p?.avatarPath, size = 40.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(personName, style = MaterialTheme.typography.titleMedium)
                }
            } else {
                val suggestions = people.filter { personName.isBlank() || it.name.contains(personName, ignoreCase = true) }
                ExposedDropdownMenuBox(expanded = peopleMenu && suggestions.isNotEmpty(), onExpandedChange = { peopleMenu = it }) {
                    OutlinedTextField(
                        value = personName,
                        onValueChange = {
                            personName = it
                            personId = 0L
                            personPhone = null
                            personAvatar = null
                            peopleMenu = true
                        },
                        label = { Text(stringResource(R.string.person)) },
                        singleLine = true,
                        leadingIcon = if (personAvatar != null || personId != 0L) {
                            {
                                val p = people.firstOrNull { it.id == personId }
                                Avatar(personName, personAvatar ?: p?.avatarPath, size = 28.dp)
                            }
                        } else null,
                        trailingIcon = {
                            IconButton(onClick = {
                                val intent = Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)
                                runCatching { contactPicker.launch(intent) }
                            }) { Icon(Icons.Default.Contacts, stringResource(R.string.pick_contact)) }
                        },
                        supportingText = {
                            if (personName.isNotBlank() && personId == 0L) Text(stringResource(R.string.new_person_hint))
                        },
                        modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable),
                    )
                    ExposedDropdownMenu(
                        expanded = peopleMenu && suggestions.isNotEmpty(),
                        onDismissRequest = { peopleMenu = false },
                    ) {
                        suggestions.take(8).forEach { p ->
                            DropdownMenuItem(
                                text = { Text(p.name) },
                                leadingIcon = { Avatar(p.name, p.avatarPath, size = 28.dp) },
                                onClick = {
                                    personId = p.id
                                    personName = p.name
                                    personAvatar = null
                                    peopleMenu = false
                                },
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(stringResource(R.string.debt_title)) },
                placeholder = { Text(stringResource(R.string.debt_title_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text(stringResource(if (monthly) R.string.amount_per_month else R.string.amount)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = amountText.isNotBlank() && amount == null,
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                InputChip(
                    selected = true,
                    onClick = { pickCurrency = true },
                    label = { Text("$currency  ${Money.symbol(currency)}") },
                )
            }

            ListItem(
                headlineContent = { Text(stringResource(R.string.monthly_debt)) },
                supportingContent = { Text(stringResource(R.string.monthly_debt_desc)) },
                leadingContent = { Icon(Icons.Default.EventRepeat, null) },
                trailingContent = { Switch(checked = monthly, onCheckedChange = { monthly = it }) },
            )
            if (monthly) {
                AssistChip(
                    onClick = { pickStart = true },
                    label = { Text(stringResource(R.string.first_instalment, LocalDate.ofEpochDay(startDate).format(fmt))) },
                    leadingIcon = { Icon(Icons.Default.CalendarMonth, null) },
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AssistChip(
                        onClick = { pickDue = true },
                        label = {
                            Text(
                                dueDate?.let { stringResource(R.string.due_on, LocalDate.ofEpochDay(it).format(fmt)) }
                                    ?: stringResource(R.string.set_due_date),
                            )
                        },
                        leadingIcon = { Icon(Icons.Default.CalendarMonth, null) },
                    )
                    if (dueDate != null) {
                        IconButton(onClick = { dueDate = null }) { Icon(Icons.Default.Close, stringResource(R.string.clear)) }
                    }
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text(stringResource(R.string.note_optional)) },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )

            Button(
                enabled = valid,
                onClick = {
                    scope.launch {
                        val pid = if (personId != 0L) personId else repo.addPerson(
                            Person(name = personName.trim(), phone = personPhone, avatarPath = personAvatar),
                        )
                        val base = existing ?: Debt(personId = pid, direction = direction, title = "", amountMinor = 0, currency = currency)
                        repo.saveDebt(
                            base.copy(
                                personId = pid,
                                direction = direction,
                                title = title.trim(),
                                amountMinor = amount ?: 0,
                                currency = currency,
                                monthly = monthly,
                                startDate = if (monthly) LocalDate.ofEpochDay(startDate).toEpochMillis() else base.startDate,
                                dueDate = if (monthly) null else dueDate?.let { LocalDate.ofEpochDay(it).toEpochMillis() },
                                endDate = if (monthly) base.endDate else null,
                                note = note.trim(),
                            ),
                        )
                        onBack()
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
            ) { Text(stringResource(R.string.save)) }
        }
    }

    if (pickCurrency) {
        val items = remember { currencyItems() }
        SearchListDialog(
            title = stringResource(R.string.currency),
            items = items,
            selected = currency,
            onDismiss = { pickCurrency = false },
            onSelect = { currency = it; pickCurrency = false },
        )
    }
    if (pickDue) {
        DatePickerModal(dueDate?.let { LocalDate.ofEpochDay(it) } ?: LocalDate.now().plusWeeks(1), onDismiss = { pickDue = false }) {
            pickDue = false
            if (it != null) dueDate = it.toEpochDay()
        }
    }
    if (pickStart) {
        DatePickerModal(LocalDate.ofEpochDay(startDate), onDismiss = { pickStart = false }) {
            pickStart = false
            if (it != null) startDate = it.toEpochDay()
        }
    }
}
