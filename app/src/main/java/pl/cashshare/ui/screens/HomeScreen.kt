package pl.cashshare.ui.screens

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
fun HomeScreen(onOpenPerson: (Long) -> Unit, onAddDebt: (Int) -> Unit, onOpenArchive: () -> Unit) {
    val repo = LocalContext.current.repository
    val people by repo.peopleWithDebts.collectAsStateWithLifecycle(initialValue = emptyList())
    val settings by repo.settings.state.collectAsStateWithLifecycle()
    var direction by rememberSaveable { mutableIntStateOf(Direction.I_OWE) }
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    val rows = people.mapNotNull { p ->
        val debts = p.debts.filter { it.debt.direction == direction && !it.isSettled }
        if (debts.isEmpty()) null else p to debts
    }.sortedByDescending { (_, d) -> d.remainingByCurrency().values.sum() }
    val total = people.flatMap { p -> p.debts.filter { it.debt.direction == direction } }.remainingByCurrency()

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text(stringResource(R.string.app_name), fontWeight = FontWeight.Bold) },
                actions = {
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
                icon = { Icon(Icons.Default.Add, null) },
                text = { Text(stringResource(R.string.add_debt)) },
            )
        },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(
                top = padding.calculateTopPadding() + 4.dp,
                bottom = padding.calculateBottomPadding() + 96.dp,
                start = 16.dp,
                end = 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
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
                        AnimatedContent(targetState = total.formatJoined(settings.currency), label = "total") { text ->
                            Text(
                                text,
                                style = MaterialTheme.typography.displaySmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(
                            stringResource(R.string.people_count, rows.size),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
            if (rows.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Outlined.Savings,
                        title = stringResource(R.string.empty_title),
                        subtitle = stringResource(if (direction == Direction.I_OWE) R.string.empty_i_owe else R.string.empty_owed),
                    )
                }
            }
            items(rows, key = { it.first.person.id }) { (p, debts) ->
                PersonCard(p, debts, settings.currency, direction, onClick = { onOpenPerson(p.person.id) })
            }
        }
    }
}

@Composable
private fun PersonCard(
    p: PersonWithDebts,
    debts: List<pl.cashshare.data.DebtWithRepayments>,
    defaultCurrency: String,
    direction: Int,
    onClick: () -> Unit,
) {
    val amountColor = if (direction == Direction.I_OWE) MoneyColors.negative() else MoneyColors.positive()
    ElevatedCard(onClick = onClick, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(p.person.name, p.person.avatarPath, size = 48.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        p.person.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            pluralDebts(debts.size),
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
            }
            Spacer(Modifier.height(12.dp))
            DebtProgress(debts.overallProgress())
        }
    }
}

@Composable
fun pluralDebts(count: Int): String =
    androidx.compose.ui.res.pluralStringResource(R.plurals.debts_count, count, count)
