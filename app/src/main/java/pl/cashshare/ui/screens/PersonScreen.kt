package pl.cashshare.ui.screens

import kotlinx.coroutines.Dispatchers
import pl.cashshare.ui.theme.popIn
import pl.cashshare.ui.theme.animatedTotals
import pl.cashshare.ui.theme.pressBounce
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Payments
import pl.cashshare.data.toEpochMillis
import pl.cashshare.ui.components.QuickPayDialog
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import pl.cashshare.R
import pl.cashshare.data.DebtWithRepayments
import pl.cashshare.data.Direction
import pl.cashshare.data.Money
import pl.cashshare.data.formatJoined
import pl.cashshare.data.isOverdue
import pl.cashshare.data.isSettled
import pl.cashshare.data.nextInstalment
import pl.cashshare.data.paid
import pl.cashshare.data.progress
import pl.cashshare.data.remaining
import pl.cashshare.data.remainingByCurrency
import pl.cashshare.data.toLocalDate
import pl.cashshare.data.total
import pl.cashshare.repository
import pl.cashshare.ui.components.Avatar
import pl.cashshare.ui.components.DebtProgress
import pl.cashshare.ui.components.LabeledValue
import pl.cashshare.ui.components.SectionTitle
import pl.cashshare.ui.theme.MoneyColors
import pl.cashshare.util.Remind
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun PersonScreen(personId: Long, onBack: () -> Unit, onOpenDebt: (Long) -> Unit, onAddDebt: (Int) -> Unit) {
    val context = LocalContext.current
    val repo = context.repository
    val data by repo.person(personId).collectAsStateWithLifecycle(initialValue = null)
    val settings by repo.settings.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var menu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var rename by remember { mutableStateOf(false) }
    var payDir by remember { mutableStateOf<Int?>(null) }

    val p = data
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(p?.person?.name.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
                },
                actions = {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, null) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.edit_person)) },
                            leadingIcon = { Icon(Icons.Default.Edit, null) },
                            onClick = { menu = false; rename = true },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.delete_person)) },
                            leadingIcon = { Icon(Icons.Default.Delete, null) },
                            onClick = { menu = false; confirmDelete = true },
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { onAddDebt(-1) },
                icon = { Icon(Icons.Default.Add, null) },
                text = { Text(stringResource(R.string.add_debt)) },
                modifier = Modifier.pressBounce(0.9f),
            )
        },
    ) { padding ->
        if (p == null) return@Scaffold
        val active = p.debts.filter { !it.isSettled }.sortedBy { it.debt.dueDate ?: Long.MAX_VALUE }
        val settled = p.debts.filter { it.isSettled }
        val iOwe = active.filter { it.debt.direction == Direction.I_OWE }
        val owedMe = active.filter { it.debt.direction == Direction.OWED_TO_ME }

        LazyColumn(
            contentPadding = PaddingValues(
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + 96.dp,
            ),
            modifier = Modifier.fillMaxSize(),
        ) {
            item {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth().padding(16.dp).popIn(),
                ) {
                    Avatar(p.person.name, p.person.avatarPath, size = 112.dp, cookie = true)
                    Spacer(Modifier.height(12.dp))
                    Text(p.person.name, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    p.person.phone?.let {
                        Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                        LabeledValue(
                            stringResource(R.string.tab_i_owe),
                            animatedTotals(iOwe.remainingByCurrency()).formatJoined(settings.currency),
                            MoneyColors.negative(),
                        )
                        LabeledValue(
                            stringResource(R.string.tab_owed_to_me),
                            animatedTotals(owedMe.remainingByCurrency()).formatJoined(settings.currency),
                            MoneyColors.positive(),
                        )
                    }
                    if (iOwe.isNotEmpty() || owedMe.isNotEmpty()) {
                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (iOwe.isNotEmpty()) {
                                Button(onClick = { payDir = Direction.I_OWE }) {
                                    Icon(Icons.Default.Payments, null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(stringResource(R.string.i_paid))
                                }
                            }
                            if (owedMe.isNotEmpty()) {
                                Button(onClick = { payDir = Direction.OWED_TO_ME }) {
                                    Icon(Icons.Default.Payments, null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(stringResource(R.string.i_received))
                                }
                            }
                        }
                    }
                    // Only when something is actually left to pay (a paid-up monthly debt has nothing to remind about).
                    if (owedMe.any { it.remaining > 0 }) {
                        Spacer(Modifier.height(8.dp))
                        val text = Remind.message(context, owedMe)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val phone = p.person.phone
                            if (!phone.isNullOrBlank()) {
                                Button(onClick = { Remind.sms(context, phone, text) }) {
                                    Icon(Icons.Default.Sms, null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(stringResource(R.string.remind_sms))
                                }
                            }
                            FilledTonalButton(onClick = { Remind.share(context, text) }) {
                                Icon(Icons.AutoMirrored.Filled.Message, null)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.remind))
                            }
                        }
                    }
                }
            }
            if (iOwe.isNotEmpty()) {
                item { SectionTitle(stringResource(R.string.tab_i_owe)) }
                items(iOwe, key = { it.debt.id }) { DebtCard(it, onClick = { onOpenDebt(it.debt.id) }) }
            }
            if (owedMe.isNotEmpty()) {
                item { SectionTitle(stringResource(R.string.tab_owed_to_me)) }
                items(owedMe, key = { it.debt.id }) { DebtCard(it, onClick = { onOpenDebt(it.debt.id) }) }
            }
            if (settled.isNotEmpty()) {
                item { SectionTitle(stringResource(R.string.settled)) }
                items(settled, key = { it.debt.id }) { DebtCard(it, onClick = { onOpenDebt(it.debt.id) }) }
            }
        }
    }

    val dir = payDir
    if (dir != null && p != null) {
        QuickPayDialog(
            personName = p.person.name,
            direction = dir,
            debts = p.debts,
            defaultCurrency = settings.currency,
            onDismiss = { payDir = null },
            onDetails = null,
            onConfirm = { currency, amount, date, note ->
                payDir = null
                scope.launch(Dispatchers.Main.immediate) {
                    repo.payTowards(p.debts.filter { it.debt.direction == dir }, currency, amount, date.toEpochMillis(), note)
                }
            },
        )
    }

    if (confirmDelete && p != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            icon = { Icon(Icons.Default.Delete, null) },
            title = { Text(stringResource(R.string.delete_person)) },
            text = { Text(stringResource(R.string.delete_person_confirm, p.person.name)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch(Dispatchers.Main.immediate) {
                        repo.deletePerson(p.person)
                        onBack()
                    }
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    if (rename && p != null) {
        var name by remember { mutableStateOf(p.person.name) }
        var phone by remember { mutableStateOf(p.person.phone.orEmpty()) }
        AlertDialog(
            onDismissRequest = { rename = false },
            icon = { Icon(Icons.Default.Edit, null) },
            title = { Text(stringResource(R.string.edit_person)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.name)) }, singleLine = true)
                    OutlinedTextField(phone, { phone = it }, label = { Text(stringResource(R.string.phone)) }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(
                    enabled = name.isNotBlank(),
                    onClick = {
                        rename = false
                        scope.launch(Dispatchers.Main.immediate) {
                            repo.updatePerson(p.person.copy(name = name.trim(), phone = phone.trim().ifEmpty { null }))
                        }
                    },
                ) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = { rename = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
fun DebtCard(d: DebtWithRepayments, onClick: () -> Unit, showPerson: String? = null) {
    val fmt = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM) }
    ElevatedCard(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).pressBounce(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (d.debt.monthly) {
                            Icon(Icons.Default.EventRepeat, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(
                            d.debt.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    val sub = buildList {
                        showPerson?.let { add(it) }
                        if (d.debt.monthly) add(stringResource(R.string.monthly_amount, Money.format(d.debt.amountMinor, d.debt.currency)))
                        d.debt.nextInstalment()?.let { add(stringResource(R.string.next_on, it.format(fmt))) }
                        d.debt.dueDate?.let { add(stringResource(R.string.due_on, it.toLocalDate().format(fmt))) }
                    }.joinToString(" · ")
                    if (sub.isNotEmpty()) {
                        Text(
                            sub,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (d.isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        Money.format(d.remaining, d.debt.currency),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        stringResource(R.string.of_total, Money.format(d.paid, d.debt.currency), Money.format(d.total, d.debt.currency)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            DebtProgress(d.progress)
        }
    }
}
