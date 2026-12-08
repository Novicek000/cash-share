package pl.cashshare.ui.screens

import kotlinx.coroutines.Dispatchers
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import pl.cashshare.ui.theme.animatedTotals
import pl.cashshare.ui.theme.popIn
import pl.cashshare.ui.theme.pressBounce
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.testTag
import pl.cashshare.ui.components.SwipeActionsBox
import pl.cashshare.data.Entry
import pl.cashshare.data.nextInstalment
import pl.cashshare.data.Person
import pl.cashshare.data.entries
import pl.cashshare.ui.components.AvatarStack
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.FilledTonalButton
import pl.cashshare.util.UpdateInfo
import pl.cashshare.util.Updates
import pl.cashshare.data.Money
import pl.cashshare.data.remaining
import pl.cashshare.data.toEpochMillis
import pl.cashshare.ui.components.Confetti
import pl.cashshare.ui.components.QuickPayDialog
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pl.cashshare.R
import pl.cashshare.data.Direction
import pl.cashshare.data.PersonWithDebts
import pl.cashshare.data.formatJoined
import pl.cashshare.data.isOverdue
import pl.cashshare.data.isSettled
import pl.cashshare.data.overallProgress
import pl.cashshare.data.remainingByCurrency
import pl.cashshare.repository
import pl.cashshare.ui.components.Avatar
import pl.cashshare.ui.components.DebtProgress
import pl.cashshare.ui.components.EmptyState
import pl.cashshare.ui.theme.MoneyColors

@Composable
fun HomeScreen(
    onOpenPerson: (Long) -> Unit,
    onOpenGroup: (String) -> Unit,
    onAddDebt: (Int) -> Unit,
    onOpenArchive: () -> Unit,
    onEditDebt: (Long) -> Unit,
    onEditGroup: (String) -> Unit,
) {
    val repo = LocalContext.current.repository
    val people by repo.peopleWithDebts.collectAsStateWithLifecycle(initialValue = emptyList())
    val settings by repo.settings.state.collectAsStateWithLifecycle()
    var direction by rememberSaveable { mutableIntStateOf(Direction.I_OWE) }
    var payFor by remember { mutableStateOf<Long?>(null) }
    var toDelete by remember { mutableStateOf<Entry?>(null) }
    var confetti by remember { mutableIntStateOf(0) }
    val snackbar = remember { SnackbarHostState() }
    val update by Updates.available.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableIntStateOf(Sort.AMOUNT) }
    var sortMenu by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val fabExpanded by remember { derivedStateOf { listState.firstVisibleItemIndex < 2 } }

    val allRows = people.entries(direction)
    val rows = allRows.filter { it.matches(query) }.sortedWith(Sort.comparator(sort))
    val total = animatedTotals(people.flatMap { p -> p.debts.filter { it.debt.direction == direction } }.remainingByCurrency())

    Box(Modifier.fillMaxSize()) {
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            LargeTopAppBar(
                title = { Text(stringResource(R.string.app_name), fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = {
                        searchOpen = !searchOpen
                        if (!searchOpen) query = ""
                    }) {
                        Icon(if (searchOpen) Icons.Default.SearchOff else Icons.Default.Search, stringResource(R.string.search))
                    }
                    Box {
                        IconButton(onClick = { sortMenu = true }) {
                            Icon(Icons.AutoMirrored.Filled.Sort, stringResource(R.string.sort))
                        }
                        DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                            Sort.all.forEach { (mode, label) ->
                                DropdownMenuItem(
                                    text = { Text(stringResource(label)) },
                                    onClick = { sort = mode; sortMenu = false },
                                    trailingIcon = if (sort == mode) {
                                        { Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.primary) }
                                    } else null,
                                )
                            }
                        }
                    }
                    IconButton(onClick = onOpenArchive) {
                        Icon(Icons.Outlined.Inventory2, stringResource(R.string.archive))
                    }
                },
                scrollBehavior = scroll,
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { onAddDebt(direction) },
                expanded = fabExpanded,
                icon = { Icon(Icons.Default.Add, null) },
                text = { Text(stringResource(R.string.add_debt)) },
                modifier = Modifier.testTag("add_debt").pressBounce(0.9f),
            )
        },
    ) { padding ->
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                top = padding.calculateTopPadding() + 4.dp,
                bottom = padding.calculateBottomPadding() + 96.dp,
                start = 16.dp,
                end = 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            update?.let { info ->
                item { UpdateBanner(info, Modifier.popIn()) }
            }
            if (searchOpen) {
                item(key = "search") {
                    val focus = remember { FocusRequester() }
                    LaunchedEffect(Unit) { focus.requestFocus() }
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        leadingIcon = { Icon(Icons.Default.Search, null) },
                        trailingIcon = if (query.isNotEmpty()) {
                            { IconButton(onClick = { query = "" }) { Icon(Icons.Default.Close, stringResource(R.string.clear)) } }
                        } else null,
                        placeholder = { Text(stringResource(R.string.search_hint)) },
                        singleLine = true,
                        shape = MaterialTheme.shapes.extraLarge,
                        modifier = Modifier.fillMaxWidth().focusRequester(focus).animateItem().testTag("search_field"),
                    )
                }
            }
            item {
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
            }
            item {
                val owe = direction == Direction.I_OWE
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (owe) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.primaryContainer,
                    ),
                    shape = MaterialTheme.shapes.extraLarge,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(24.dp)) {
                        Text(
                            stringResource(if (owe) R.string.total_i_owe else R.string.total_owed_to_me),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            total.formatJoined(settings.currency),
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            stringResource(
                                R.string.people_count,
                                rows.flatMap { e ->
                                    when (e) {
                                        is Entry.PersonEntry -> listOf(e.person.id)
                                        is Entry.GroupEntry -> e.members.map { it.first.id }
                                    }
                                }.distinct().size,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
            if (rows.isEmpty() && allRows.isNotEmpty()) {
                item(key = "no_results") {
                    EmptyState(
                        icon = Icons.Default.SearchOff,
                        title = stringResource(R.string.no_results),
                        subtitle = stringResource(R.string.no_results_hint),
                        modifier = Modifier.animateItem(),
                    )
                }
            }
            if (allRows.isEmpty()) {
                item(key = "empty_$direction") {
                    EmptyState(
                        modifier = Modifier.animateItem(),
                        icon = Icons.Outlined.Savings,
                        title = stringResource(R.string.empty_title),
                        subtitle = stringResource(if (direction == Direction.I_OWE) R.string.empty_i_owe else R.string.empty_owed),
                    )
                }
            }
            itemsIndexed(rows, key = { _, e -> e.key }) { index, entry ->
                SwipeActionsBox(
                    tag = entry.key,
                    onEdit = {
                        when (entry) {
                            is Entry.GroupEntry -> onEditGroup(entry.groupId)
                            is Entry.PersonEntry ->
                                if (entry.debts.size == 1) onEditDebt(entry.debts.first().debt.id) else onOpenPerson(entry.person.id)
                        }
                    },
                    onDelete = { toDelete = entry },
                    modifier = Modifier.animateItem().popIn(if (index < 6) index else 0),
                ) {
                    when (entry) {
                        is Entry.PersonEntry -> PersonCard(
                            entry.person, entry.debts, settings.currency, direction,
                            onClick = { payFor = entry.person.id },
                            onDetails = { onOpenPerson(entry.person.id) },
                        )
                        is Entry.GroupEntry -> GroupCard(entry, settings.currency, direction, onClick = { onOpenGroup(entry.groupId) })
                    }
                }
            }
        }
    }
    Confetti(confetti)
    }

    toDelete?.let { entry ->
        val name = when (entry) {
            is Entry.PersonEntry -> entry.person.name
            is Entry.GroupEntry -> entry.title
        }
        AlertDialog(
            onDismissRequest = { toDelete = null },
            icon = { Icon(Icons.Default.Delete, null) },
            title = { Text(stringResource(R.string.delete_entry_title)) },
            text = { Text(stringResource(R.string.delete_entry_confirm, name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        toDelete = null
                        scope.launch(Dispatchers.Main.immediate) {
                            val removed = repo.deleteDebts(entry.debts)
                            snackbar.currentSnackbarData?.dismiss()
                            val res = withTimeoutOrNull(10_000) {
                                snackbar.showSnackbar(
                                    message = context.getString(R.string.deleted_name, name),
                                    actionLabel = context.getString(R.string.restore_deleted),
                                    duration = SnackbarDuration.Indefinite,
                                )
                            }
                            if (res == null) snackbar.currentSnackbarData?.dismiss()
                            if (res == SnackbarResult.ActionPerformed) repo.restore(removed)
                        }
                    },
                    modifier = Modifier.testTag("confirm_delete"),
                ) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    val payPerson = rows.filterIsInstance<Entry.PersonEntry>().firstOrNull { it.person.id == payFor }
    if (payPerson != null) {
        QuickPayDialog(
            personName = payPerson.person.name,
            direction = direction,
            debts = payPerson.debts,
            defaultCurrency = settings.currency,
            onDismiss = { payFor = null },
            onDetails = { payFor = null; onOpenPerson(payPerson.person.id) },
            onConfirm = { currency, amount, date, note ->
                payFor = null
                val open = payPerson.debts.filter { it.debt.direction == direction }
                val before = open.filter { it.debt.currency == currency }.sumOf { it.remaining }
                scope.launch(Dispatchers.Main.immediate) {
                    val created = repo.payTowards(open, currency, amount, date.toEpochMillis(), note)
                    if (amount >= before) confetti++
                    val res = snackbar.showSnackbar(
                        message = context.getString(R.string.repayment_added, Money.format(amount, currency)),
                        actionLabel = context.getString(R.string.undo),
                        duration = SnackbarDuration.Short,
                    )
                    if (res == SnackbarResult.ActionPerformed) repo.deleteRepayments(created)
                }
            },
        )
    }
}

@Composable
private fun PersonCard(
    person: Person,
    debts: List<pl.cashshare.data.DebtWithRepayments>,
    defaultCurrency: String,
    direction: Int,
    onClick: () -> Unit,
    onDetails: () -> Unit,
) {
    val amountColor = if (direction == Direction.I_OWE) MoneyColors.negative() else MoneyColors.positive()
    ElevatedCard(onClick = onClick, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth().pressBounce()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(person.name, person.avatarPath, size = 48.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        person.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val next = debts.filter { it.debt.monthly }.mapNotNull { it.debt.nextInstalment() }.minOrNull()
                        Text(
                            pluralDebts(debts.size) + (next?.let {
                                " · " + stringResource(R.string.next_on, it.format(java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM)))
                            } ?: ""),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (debts.any { it.debt.monthly }) {
                            Spacer(Modifier.width(6.dp))
                            Icon(Icons.Default.EventRepeat, null, Modifier.padding(0.dp), tint = MaterialTheme.colorScheme.primary)
                        }
                        if (debts.any { it.isOverdue }) {
                            Spacer(Modifier.width(6.dp))
                            Icon(Icons.Default.Warning, null, tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                Text(
                    debts.remainingByCurrency().formatJoined(defaultCurrency),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = amountColor,
                )
                IconButton(onClick = onDetails) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.show_details))
                }
            }
            Spacer(Modifier.height(12.dp))
            DebtProgress(debts.overallProgress())
        }
    }
}

@Composable
private fun GroupCard(entry: Entry.GroupEntry, defaultCurrency: String, direction: Int, onClick: () -> Unit) {
    val amountColor = if (direction == Direction.I_OWE) MoneyColors.negative() else MoneyColors.positive()
    ElevatedCard(onClick = onClick, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth().pressBounce()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AvatarStack(entry.members.map { it.first })
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(entry.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        entry.members.joinToString(", ") { it.first.name },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    entry.debts.remainingByCurrency().formatJoined(defaultCurrency),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = amountColor,
                )
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.padding(start = 4.dp))
            }
            Spacer(Modifier.height(12.dp))
            DebtProgress(entry.debts.overallProgress())
        }
    }
}

@Composable
fun UpdateBanner(info: UpdateInfo, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        shape = MaterialTheme.shapes.large,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.SystemUpdate, null)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.update_available_title, info.version), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.update_available_text), style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.width(8.dp))
            val apk by Updates.downloaded.collectAsStateWithLifecycle()
            val busy by Updates.downloading.collectAsStateWithLifecycle()
            val scope = rememberCoroutineScope()
            FilledTonalButton(
                enabled = !busy,
                onClick = {
                    val file = apk
                    if (file != null) {
                        Updates.install(context, file)
                    } else {
                        scope.launch(Dispatchers.Main.immediate) {
                            val f = Updates.download(context, info)
                            if (f != null) Updates.install(context, f)
                            else runCatching {
                                context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(info.pageUrl)))
                            }
                        }
                    }
                },
            ) {
                Text(
                    stringResource(
                        when {
                            busy -> R.string.downloading
                            apk != null -> R.string.install
                            else -> R.string.download
                        },
                    ),
                )
            }
        }
    }
}

/** Sort modes of the main list. */
private object Sort {
    const val AMOUNT = 0
    const val NAME = 1
    const val DUE = 2
    const val NEWEST = 3

    val all = listOf(AMOUNT to R.string.sort_amount, NAME to R.string.sort_name, DUE to R.string.sort_due, NEWEST to R.string.sort_newest)

    private fun Entry.name(): String = when (this) {
        is Entry.PersonEntry -> person.name
        is Entry.GroupEntry -> title
    }

    private fun Entry.nextDate(): Long = debts.mapNotNull { d ->
        if (d.debt.monthly) d.debt.nextInstalment()?.toEpochMillis() else d.debt.dueDate
    }.minOrNull() ?: Long.MAX_VALUE

    fun comparator(mode: Int): Comparator<Entry> = when (mode) {
        NAME -> compareBy { it.name().lowercase() }
        DUE -> compareBy { it.nextDate() }
        NEWEST -> compareByDescending { e -> e.debts.maxOfOrNull { it.debt.createdAt } ?: 0L }
        else -> compareByDescending { e -> e.debts.remainingByCurrency().values.sum() }
    }
}

/** Search across names, titles and notes. */
private fun Entry.matches(query: String): Boolean {
    val q = query.trim()
    if (q.isEmpty()) return true
    val names = when (this) {
        is Entry.PersonEntry -> listOf(person.name)
        is Entry.GroupEntry -> members.map { it.first.name } + title
    }
    return (names + debts.map { it.debt.title } + debts.map { it.debt.note }).any { it.contains(q, ignoreCase = true) }
}

@Composable
fun pluralDebts(count: Int): String =
    androidx.compose.ui.res.pluralStringResource(R.plurals.debts_count, count, count)
