package pl.cashshare.ui.screens

import kotlinx.coroutines.Dispatchers
import pl.cashshare.ui.theme.pressBounce
import pl.cashshare.ui.theme.popIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import pl.cashshare.R
import pl.cashshare.data.Direction
import pl.cashshare.data.Money
import pl.cashshare.data.formatJoined
import pl.cashshare.data.group
import pl.cashshare.data.isSettled
import pl.cashshare.data.overallProgress
import pl.cashshare.data.paid
import pl.cashshare.data.remaining
import pl.cashshare.data.remainingByCurrency
import pl.cashshare.data.toEpochMillis
import pl.cashshare.data.total
import pl.cashshare.repository
import pl.cashshare.ui.components.Avatar
import pl.cashshare.ui.components.AvatarStack
import pl.cashshare.ui.components.Confetti
import pl.cashshare.ui.components.DebtProgress
import pl.cashshare.ui.components.QuickPayDialog
import pl.cashshare.ui.components.SectionTitle
import pl.cashshare.util.Remind

@Composable
fun GroupScreen(groupId: String, onEdit: (String) -> Unit, onBack: () -> Unit, onOpenDebt: (Long) -> Unit, onOpenPerson: (Long) -> Unit) {
    val context = LocalContext.current
    val repo = context.repository
    val people by repo.peopleWithDebts.collectAsStateWithLifecycle(initialValue = null)
    val settings by repo.settings.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var payFor by remember { mutableStateOf<Long?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var confetti by remember { mutableIntStateOf(0) }

    val g = people?.group(groupId)
    Box(Modifier.fillMaxSize()) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbar) },
            topBar = {
                TopAppBar(
                    title = { Text(g?.title.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    navigationIcon = {
                        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
                    },
                    actions = {
                        IconButton(onClick = { onEdit(groupId) }) { Icon(Icons.Default.Edit, stringResource(R.string.edit)) }
                        IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Default.Delete, stringResource(R.string.delete)) }
                    },
                )
            },
        ) { padding ->
            if (g == null) return@Scaffold
            val direction = g.debts.first().debt.direction
            val owe = direction == Direction.I_OWE
            LazyColumn(
                contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 24.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (owe) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.primaryContainer,
                        ),
                        shape = MaterialTheme.shapes.extraLarge,
                        modifier = Modifier.fillMaxWidth().padding(16.dp).popIn(),
                    ) {
                        Column(Modifier.padding(24.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AvatarStack(g.members.map { it.first })
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    pluralStringResource(R.plurals.people_in_group, g.members.size, g.members.size),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            }
                            Spacer(Modifier.height(16.dp))
                            Text(stringResource(R.string.remaining), style = MaterialTheme.typography.labelLarge)
                            Text(
                                g.debts.remainingByCurrency().formatJoined(settings.currency),
                                style = MaterialTheme.typography.displaySmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(Modifier.height(16.dp))
                            DebtProgress(g.debts.overallProgress(), thick = true)
                            Spacer(Modifier.height(8.dp))
                            val byCur = g.debts.groupBy { it.debt.currency }
                            Text(
                                byCur.entries.joinToString(" + ") { (c, l) ->
                                    Money.format(l.sumOf { it.paid }, c) + " / " + Money.format(l.sumOf { it.total }, c)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            val unpaid = g.members.filter { (_, d) -> d.any { !it.isSettled && it.remaining > 0 } }
                            if (!owe && unpaid.isNotEmpty()) {
                                Spacer(Modifier.height(16.dp))
                                Button(
                                    onClick = {
                                        val text = Remind.groupMessage(context, g.title, unpaid.map { it.first.name to it.second })
                                        val withPhone = unpaid.mapNotNull { it.first.phone?.takeIf { p -> p.isNotBlank() } }
                                        if (withPhone.isEmpty()) {
                                            Remind.share(context, text)
                                        } else {
                                            val missing = unpaid.filter { it.first.phone.isNullOrBlank() }.map { it.first.name }
                                            if (missing.isNotEmpty()) {
                                                android.widget.Toast.makeText(
                                                    context,
                                                    context.getString(R.string.remind_no_phone, missing.joinToString(", ")),
                                                    android.widget.Toast.LENGTH_LONG,
                                                ).show()
                                            }
                                            Remind.smsGroup(context, withPhone, text)
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Message, null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(stringResource(R.string.remind_everyone))
                                }
                            }
                        }
                    }
                }
                item { SectionTitle(stringResource(R.string.people)) }
                items(g.members, key = { it.first.id }) { (person, debts) ->
                    val done = debts.all { it.isSettled }
                    ElevatedCard(
                        onClick = { if (!done) payFor = person.id else onOpenPerson(person.id) },
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).pressBounce(),
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Avatar(person.name, person.avatarPath, size = 40.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(person.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        if (done) stringResource(R.string.fully_paid)
                                        else stringResource(
                                            R.string.of_total,
                                            debts.groupBy { it.debt.currency }.entries.joinToString(" + ") { (c, l) -> Money.format(l.sumOf { it.paid }, c) },
                                            debts.groupBy { it.debt.currency }.entries.joinToString(" + ") { (c, l) -> Money.format(l.sumOf { it.total }, c) },
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (done) {
                                    Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.primary)
                                } else {
                                    // Monthly debt paid up for now: nothing to remind about.
                                    val paidUp = debts.all { it.remaining <= 0 }
                                    if (paidUp) {
                                        Icon(Icons.Default.Check, stringResource(R.string.fully_paid), tint = MaterialTheme.colorScheme.primary)
                                        Spacer(Modifier.width(8.dp))
                                    } else {
                                        Text(
                                            debts.remainingByCurrency().formatJoined(settings.currency),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                    if (!owe && !paidUp) {
                                        IconButton(onClick = {
                                            val text = Remind.message(context, debts)
                                            val phone = person.phone
                                            if (!phone.isNullOrBlank()) Remind.sms(context, phone, text) else Remind.share(context, text)
                                        }) { Icon(Icons.AutoMirrored.Filled.Message, stringResource(R.string.remind)) }
                                    }
                                    FilledTonalIconButton(onClick = { payFor = person.id }) {
                                        Icon(Icons.Default.Payments, stringResource(R.string.add_repayment))
                                    }
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            DebtProgress(debts.overallProgress())
                        }
                    }
                }
                item { SectionTitle(stringResource(R.string.items)) }
                val byTitle = g.debts.groupBy { it.debt.title }
                items(byTitle.keys.toList(), key = { "t$it" }) { title ->
                    val l = byTitle.getValue(title)
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Text(
                            l.groupBy { it.debt.currency }.entries.joinToString(" + ") { (c, x) -> Money.format(x.sumOf { it.total }, c) },
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
        Confetti(confetti)
    }

    val member = g?.members?.firstOrNull { it.first.id == payFor }
    if (g != null && member != null) {
        val direction = g.debts.first().debt.direction
        QuickPayDialog(
            personName = member.first.name,
            direction = direction,
            debts = member.second,
            defaultCurrency = settings.currency,
            onDismiss = { payFor = null },
            onDetails = { payFor = null; onOpenPerson(member.first.id) },
            onConfirm = { currency, amount, date, note ->
                payFor = null
                val before = member.second.filter { it.debt.currency == currency }.sumOf { it.remaining }
                scope.launch(Dispatchers.Main.immediate) {
                    val created = repo.payTowards(member.second, currency, amount, date.toEpochMillis(), note)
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

    if (confirmDelete && g != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            icon = { Icon(Icons.Default.Delete, null) },
            title = { Text(stringResource(R.string.delete_entry_title)) },
            text = { Text(stringResource(R.string.delete_entry_confirm, g.title)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch(Dispatchers.Main.immediate) {
                        g.debts.forEach { repo.deleteDebt(it.debt) }
                        onBack()
                    }
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
