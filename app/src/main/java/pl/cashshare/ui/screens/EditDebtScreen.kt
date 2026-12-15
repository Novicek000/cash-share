package pl.cashshare.ui.screens

import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import android.app.Activity
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.saveable.Saver
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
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
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.EventBusy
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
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

/** A person chosen in the form: existing ([id] != 0) or new (created on save). */
@Serializable
data class PickedPerson(val id: Long, val name: String, val phone: String? = null, val avatarPath: String? = null)

@Serializable
data class LineItem(val title: String = "", val amount: String = "", val orig: String? = null)

private val pickedSaver = Saver<List<PickedPerson>, String>(
    save = { Json.encodeToString(ListSerializer(PickedPerson.serializer()), it) },
    restore = { Json.decodeFromString(ListSerializer(PickedPerson.serializer()), it) },
)
private val itemsSaver = Saver<List<LineItem>, String>(
    save = { Json.encodeToString(ListSerializer(LineItem.serializer()), it) },
    restore = { Json.decodeFromString(ListSerializer(LineItem.serializer()), it) },
)

/** Splits [total] into [n] parts that add up exactly (the first parts get the extra cents). */
fun splitEvenly(total: Long, n: Int): List<Long> {
    if (n <= 0) return emptyList()
    val base = total / n
    val extra = (total % n).toInt()
    return List(n) { i -> base + if (i < extra) 1 else 0 }
}

@Composable
fun EditDebtScreen(debtId: Long, initialPersonId: Long, initialDirection: Int, onBack: () -> Unit, groupId: String? = null) {
    val context = LocalContext.current
    val repo = context.repository
    val scope = rememberCoroutineScope()
    val people by repo.people.collectAsStateWithLifecycle(initialValue = emptyList())
    val settings = repo.settings.current
    val fmt = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM) }
    val editing = debtId != 0L
    val editingGroup = groupId != null

    var loaded by rememberSaveable { mutableStateOf(!editing && !editingGroup) }
    var groupDebts by remember { mutableStateOf<List<Debt>>(emptyList()) }
    var existing by remember { mutableStateOf<Debt?>(null) }
    var picked by rememberSaveable(stateSaver = pickedSaver) { mutableStateOf(emptyList<PickedPerson>()) }
    var personQuery by rememberSaveable { mutableStateOf("") }
    var direction by rememberSaveable { mutableIntStateOf(if (initialDirection >= 0) initialDirection else Direction.I_OWE) }
    var items by rememberSaveable(stateSaver = itemsSaver) { mutableStateOf(listOf(LineItem())) }
    var splitEqually by rememberSaveable { mutableStateOf(false) }
    var currency by rememberSaveable { mutableStateOf(settings.currency) }
    var monthly by rememberSaveable { mutableStateOf(false) }
    var startDate by rememberSaveable { mutableStateOf(LocalDate.now().toEpochDay()) }
    var dueDate by rememberSaveable { mutableStateOf<Long?>(null) }
    var endDate by rememberSaveable { mutableStateOf<Long?>(null) }
    var payFrom by rememberSaveable { mutableStateOf<Int?>(null) }
    var payTo by rememberSaveable { mutableStateOf<Int?>(null) }
    var pickWindow by remember { mutableStateOf(false) }
    var note by rememberSaveable { mutableStateOf("") }

    var pickCurrency by remember { mutableStateOf(false) }
    var pickDue by remember { mutableStateOf(false) }
    var pickStart by remember { mutableStateOf(false) }
    var pickEnd by remember { mutableStateOf(false) }
    var peopleMenu by remember { mutableStateOf(false) }

    LaunchedEffect(debtId) {
        if (editing && existing == null) {
            val d = repo.debtOnce(debtId) ?: return@LaunchedEffect
            existing = d
            if (!loaded) {
                val p = repo.personOnce(d.personId)
                picked = listOf(PickedPerson(d.personId, p?.name.orEmpty(), p?.phone, p?.avatarPath))
                direction = d.direction
                items = listOf(LineItem(d.title, Money.toInput(d.amountMinor)))
                currency = d.currency
                monthly = d.monthly
                startDate = d.startDate.toLocalDate().toEpochDay()
                dueDate = d.dueDate?.toLocalDate()?.toEpochDay()
                endDate = d.endDate?.toLocalDate()?.toEpochDay()
                payFrom = d.payFromDay
                payTo = d.payToDay
                note = d.note
                loaded = true
            }
        }
    }
    LaunchedEffect(groupId) {
        if (groupId == null) return@LaunchedEffect
        val debts = repo.groupOnce(groupId)
        groupDebts = debts
        if (loaded || debts.isEmpty()) return@LaunchedEffect
        val first = debts.first()
        picked = debts.map { it.personId }.distinct().mapNotNull { pid ->
            repo.personOnce(pid)?.let { PickedPerson(it.id, it.name, it.phone, it.avatarPath) }
        }
        var anySplit = false
        items = debts.groupBy { it.title }.map { (title, l) ->
            val amounts = l.map { it.amountMinor }
            if (amounts.distinct().size == 1) {
                LineItem(title, Money.toInput(amounts.first()), title)
            } else {
                anySplit = true
                LineItem(title, Money.toInput(amounts.sum()), title)
            }
        }
        splitEqually = anySplit
        direction = first.direction
        currency = first.currency
        monthly = first.monthly
        startDate = first.startDate.toLocalDate().toEpochDay()
        dueDate = first.dueDate?.toLocalDate()?.toEpochDay()
        endDate = first.endDate?.toLocalDate()?.toEpochDay()
        payFrom = first.payFromDay
        payTo = first.payToDay
        note = first.note
        loaded = true
    }

    LaunchedEffect(initialPersonId) {
        if (!editing && initialPersonId != 0L && picked.isEmpty()) {
            repo.personOnce(initialPersonId)?.let { picked = listOf(PickedPerson(it.id, it.name, it.phone, it.avatarPath)) }
        }
    }

    fun addPicked(p: PickedPerson) {
        if (picked.none { (p.id != 0L && it.id == p.id) || it.name.equals(p.name, ignoreCase = true) }) picked = picked + p
        personQuery = ""
        peopleMenu = false
    }

    val contactPicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val uri = res.data?.data
        if (res.resultCode == Activity.RESULT_OK && uri != null) {
            scope.launch(Dispatchers.Main.immediate) {
                Contacts.read(context, uri)?.let { c ->
                    val match = people.firstOrNull { it.name.equals(c.name, ignoreCase = true) }
                    addPicked(
                        if (match != null) PickedPerson(match.id, match.name, match.phone, match.avatarPath)
                        else PickedPerson(0L, c.name, c.phone, c.avatarPath),
                    )
                }
            }
        }
    }

    val parsed = items.map { Money.parse(it.amount) }
    val itemsValid = items.isNotEmpty() && items.indices.all { i ->
        items[i].title.isNotBlank() && (parsed[i] ?: 0L) > 0
    }
    val total = parsed.sumOf { it ?: 0L }
    // A name typed in the field counts as a person even if "+" was not tapped.
    val typed = personQuery.trim()
    val pendingPerson = if (!editing && typed.isNotEmpty() && picked.none { it.name.equals(typed, ignoreCase = true) }) {
        people.firstOrNull { it.name.equals(typed, ignoreCase = true) }
            ?.let { PickedPerson(it.id, it.name, it.phone, it.avatarPath) }
            ?: PickedPerson(0L, typed)
    } else null
    val allPeople = if (pendingPerson != null) picked + pendingPerson else picked
    val peopleCount = allPeople.size
    val valid = peopleCount > 0 && itemsValid
    val multi = peopleCount > 1 && !editing

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (!editing && !editingGroup) R.string.new_debt else R.string.edit_debt)) },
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

            // People
            Text(
                stringResource(if (direction == Direction.I_OWE) R.string.who_i_owe else R.string.who_owes_me),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            if (picked.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    picked.forEach { p ->
                        InputChip(
                            selected = true,
                            onClick = { if (!editing) picked = picked - p },
                            label = { Text(p.name) },
                            avatar = { Avatar(p.name, p.avatarPath, size = 24.dp) },
                            trailingIcon = if (!editing) { { Icon(Icons.Default.Close, stringResource(R.string.clear)) } } else null,
                        )
                    }
                }
            }
            if (!editing) {
                val suggestions = people.filter { p ->
                    picked.none { it.id == p.id } && (personQuery.isBlank() || p.name.contains(personQuery, ignoreCase = true))
                }
                ExposedDropdownMenuBox(expanded = peopleMenu && suggestions.isNotEmpty(), onExpandedChange = { peopleMenu = it }) {
                    OutlinedTextField(
                        value = personQuery,
                        onValueChange = {
                            personQuery = it
                            peopleMenu = true
                        },
                        label = { Text(stringResource(if (picked.isEmpty()) R.string.person_name else R.string.add_another_person)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = {
                            if (personQuery.isNotBlank()) {
                                val match = people.firstOrNull { it.name.equals(personQuery.trim(), ignoreCase = true) }
                                addPicked(
                                    if (match != null) PickedPerson(match.id, match.name, match.phone, match.avatarPath)
                                    else PickedPerson(0L, personQuery.trim()),
                                )
                            }
                        }),
                        trailingIcon = {
                            Row {
                                if (personQuery.isNotBlank()) {
                                    IconButton(onClick = {
                                        val match = people.firstOrNull { it.name.equals(personQuery.trim(), ignoreCase = true) }
                                        addPicked(
                                            if (match != null) PickedPerson(match.id, match.name, match.phone, match.avatarPath)
                                            else PickedPerson(0L, personQuery.trim()),
                                        )
                                    }) { Icon(Icons.Default.PersonAdd, stringResource(R.string.add_person)) }
                                }
                                IconButton(onClick = {
                                    val intent = Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)
                                    runCatching { contactPicker.launch(intent) }
                                }) { Icon(Icons.Default.Contacts, stringResource(R.string.pick_contact)) }
                            }
                        },
                        supportingText = { Text(stringResource(R.string.people_hint)) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable).testTag("person_field"),
                    )
                    ExposedDropdownMenu(
                        expanded = peopleMenu && suggestions.isNotEmpty(),
                        onDismissRequest = { peopleMenu = false },
                    ) {
                        suggestions.take(8).forEach { p ->
                            DropdownMenuItem(
                                text = { Text(p.name) },
                                leadingIcon = { Avatar(p.name, p.avatarPath, size = 28.dp) },
                                onClick = { addPicked(PickedPerson(p.id, p.name, p.phone, p.avatarPath)) },
                            )
                        }
                    }
                }
            }

            // Items
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.items),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                InputChip(
                    selected = true,
                    onClick = { pickCurrency = true },
                    label = { Text("$currency  ${Money.symbol(currency)}") },
                )
            }
            items.forEachIndexed { index, item ->
                Row(verticalAlignment = Alignment.Top) {
                    OutlinedTextField(
                        value = item.title,
                        onValueChange = { v -> items = items.toMutableList().also { it[index] = item.copy(title = v) } },
                        label = { Text(stringResource(R.string.debt_title)) },
                        placeholder = { Text(stringResource(R.string.debt_title_hint_short)) },
                        singleLine = true,
                        modifier = Modifier.weight(1.4f).testTag("title_$index"),
                    )
                    Spacer(Modifier.width(8.dp))
                    OutlinedTextField(
                        value = item.amount,
                        onValueChange = { v -> items = items.toMutableList().also { it[index] = item.copy(amount = v) } },
                        label = { Text(stringResource(if (monthly) R.string.amount_per_month_short else R.string.amount)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        isError = item.amount.isNotBlank() && parsed[index] == null,
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("amount_$index"),
                    )
                    if (items.size > 1) {
                        IconButton(onClick = { items = items.toMutableList().also { it.removeAt(index) } }, modifier = Modifier.padding(top = 8.dp)) {
                            Icon(Icons.Default.RemoveCircleOutline, stringResource(R.string.remove_item))
                        }
                    }
                }
            }
            if (!editing) {
                OutlinedButton(onClick = { items = items + LineItem() }) {
                    Icon(Icons.Default.Add, null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.add_item))
                }
            }

            // Total
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.total), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Text(
                            Money.format(total, currency),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    if (multi) {
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.split_equally), style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    stringResource(if (splitEqually) R.string.split_equally_on else R.string.split_equally_off),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(checked = splitEqually, onCheckedChange = { splitEqually = it })
                        }
                        Spacer(Modifier.height(4.dp))
                        val perPerson = if (splitEqually) splitEvenly(total, peopleCount).first() else total
                        Text(
                            stringResource(R.string.per_person, Money.format(perPerson, currency)),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            stringResource(R.string.all_people_total, Money.format(if (splitEqually) total else total * peopleCount, currency)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AssistChip(
                        onClick = { pickEnd = true },
                        label = {
                            Text(
                                endDate?.let { stringResource(R.string.last_instalment, LocalDate.ofEpochDay(it).format(fmt)) }
                                    ?: stringResource(R.string.set_last_instalment),
                            )
                        },
                        leadingIcon = { Icon(Icons.Default.EventBusy, null) },
                        modifier = Modifier.testTag("pickEnd"),
                    )
                    if (endDate != null) {
                        IconButton(onClick = { endDate = null }) { Icon(Icons.Default.Close, stringResource(R.string.clear)) }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AssistChip(
                        onClick = { pickWindow = true },
                        label = {
                            Text(
                                if (payFrom != null && payTo != null) stringResource(R.string.pay_window, payFrom!!, payTo!!)
                                else stringResource(R.string.set_pay_window),
                            )
                        },
                        leadingIcon = { Icon(Icons.Default.DateRange, null) },
                        modifier = Modifier.testTag("pickWindow"),
                    )
                    if (payFrom != null) {
                        IconButton(onClick = { payFrom = null; payTo = null }) { Icon(Icons.Default.Close, stringResource(R.string.clear)) }
                    }
                }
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

            if (!valid) {
                Text(
                    stringResource(if (peopleCount == 0) R.string.need_person else R.string.need_items),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Button(
                enabled = valid,
                onClick = {
                    scope.launch(Dispatchers.Main.immediate) {
                        val startMillis = LocalDate.ofEpochDay(startDate).toEpochMillis()
                        val dueMillis = dueDate?.let { LocalDate.ofEpochDay(it).toEpochMillis() }
                        val windowFrom = if (monthly) payFrom else null
                        val windowTo = if (monthly) payTo else null
                        val endMillis = endDate?.takeIf { monthly && it >= startDate }?.let { LocalDate.ofEpochDay(it).toEpochMillis() }
                        if (editingGroup) {
                            val ids = allPeople.map { p ->
                                if (p.id != 0L) p.id
                                else repo.addPerson(Person(name = p.name, phone = p.phone, avatarPath = p.avatarPath))
                            }
                            val gid = groupId!!
                            val wanted = mutableListOf<Debt>()
                            items.forEachIndexed { i, item ->
                                val amt = parsed[i] ?: 0L
                                val parts = if (ids.size > 1 && splitEqually) splitEvenly(amt, ids.size) else List(ids.size) { amt }
                                ids.forEachIndexed { pi, pid ->
                                    val old = groupDebts.firstOrNull { it.personId == pid && it.title == (item.orig ?: item.title) }
                                    val base = old ?: Debt(personId = pid, direction = direction, title = "", amountMinor = 0, currency = currency, groupId = gid)
                                    wanted += base.copy(
                                        personId = pid,
                                        direction = direction,
                                        title = item.title.trim(),
                                        amountMinor = parts[pi],
                                        currency = currency,
                                        monthly = monthly,
                                        startDate = if (monthly) startMillis else base.startDate,
                                        dueDate = if (monthly) null else dueMillis,
                                        endDate = endMillis,
                                        payFromDay = windowFrom,
                                        payToDay = windowTo,
                                        note = note.trim(),
                                        groupId = gid,
                                    )
                                }
                            }
                            repo.saveGroup(groupDebts, wanted)
                        } else if (editing) {
                            val base = existing ?: return@launch
                            repo.saveDebt(
                                base.copy(
                                    direction = direction,
                                    title = items.first().title.trim(),
                                    amountMinor = parsed.first() ?: 0,
                                    currency = currency,
                                    monthly = monthly,
                                    startDate = if (monthly) startMillis else base.startDate,
                                    dueDate = if (monthly) null else dueMillis,
                                    endDate = endMillis,
                                        payFromDay = windowFrom,
                                        payToDay = windowTo,
                                    note = note.trim(),
                                ),
                            )
                        } else {
                            val ids = allPeople.map { p ->
                                if (p.id != 0L) p.id
                                else repo.addPerson(Person(name = p.name, phone = p.phone, avatarPath = p.avatarPath))
                            }
                            val groupId = if (ids.size > 1) java.util.UUID.randomUUID().toString() else null
                            items.forEachIndexed { i, item ->
                                val amt = parsed[i] ?: 0L
                                val parts = if (multi && splitEqually) splitEvenly(amt, ids.size) else List(ids.size) { amt }
                                ids.forEachIndexed { pi, pid ->
                                    repo.saveDebt(
                                        Debt(
                                            personId = pid,
                                            direction = direction,
                                            title = item.title.trim(),
                                            amountMinor = parts[pi],
                                            currency = currency,
                                            monthly = monthly,
                                            startDate = if (monthly) startMillis else System.currentTimeMillis(),
                                            dueDate = if (monthly) null else dueMillis,
                                            endDate = endMillis,
                                        payFromDay = windowFrom,
                                        payToDay = windowTo,
                                            note = note.trim(),
                                            groupId = groupId,
                                        ),
                                    )
                                }
                            }
                        }
                        onBack()
                    }
                },
                modifier = Modifier.fillMaxWidth().height(56.dp).testTag("save"),
            ) { Text(stringResource(R.string.save)) }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (pickCurrency) {
        val list = remember { currencyItems() }
        SearchListDialog(
            title = stringResource(R.string.currency),
            items = list,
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
    if (pickWindow) {
        PayWindowDialog(
            initialFrom = payFrom ?: 1,
            initialTo = payTo ?: 10,
            onDismiss = { pickWindow = false },
            onPicked = { f, t -> payFrom = f; payTo = t; pickWindow = false },
        )
    }
    if (pickEnd) {
        val initial = endDate?.let { LocalDate.ofEpochDay(it) } ?: LocalDate.ofEpochDay(startDate).plusMonths(5)
        DatePickerModal(initial, onDismiss = { pickEnd = false }) {
            pickEnd = false
            if (it != null) endDate = maxOf(it.toEpochDay(), startDate)
        }
    }
    if (pickStart) {
        DatePickerModal(LocalDate.ofEpochDay(startDate), onDismiss = { pickStart = false }) {
            pickStart = false
            if (it != null) startDate = it.toEpochDay()
        }
    }
}


/** Picks the days of each month in which a monthly debt should be paid, e.g. 1st–10th. */
@Composable
private fun PayWindowDialog(initialFrom: Int, initialTo: Int, onDismiss: () -> Unit, onPicked: (Int, Int) -> Unit) {
    var range by remember { mutableStateOf(initialFrom.toFloat()..initialTo.toFloat()) }
    val from = range.start.roundToInt()
    val to = range.endInclusive.roundToInt()
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.DateRange, null) },
        title = { Text(stringResource(R.string.pay_window_title)) },
        text = {
            Column {
                androidx.compose.animation.AnimatedContent(
                    targetState = from to to,
                    label = "window",
                ) { (a, b) ->
                    Text(
                        stringResource(R.string.pay_window_value, a, b),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(Modifier.height(12.dp))
                androidx.compose.material3.RangeSlider(
                    value = range,
                    onValueChange = { range = it },
                    valueRange = 1f..31f,
                    steps = 29,
                    modifier = Modifier.testTag("windowSlider"),
                )
                Text(
                    stringResource(R.string.pay_window_desc, from, to),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = { onPicked(from, to) }, modifier = Modifier.testTag("windowOk")) {
                Text(stringResource(R.string.ok))
            }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}
