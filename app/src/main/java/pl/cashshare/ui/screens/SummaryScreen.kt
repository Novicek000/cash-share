package pl.cashshare.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pl.cashshare.R
import pl.cashshare.data.Direction
import pl.cashshare.data.Money
import pl.cashshare.data.isOverdue
import pl.cashshare.data.isSettled
import pl.cashshare.data.remaining
import pl.cashshare.data.toDwr
import pl.cashshare.repository
import pl.cashshare.ui.components.EmptyState
import pl.cashshare.ui.components.LabeledValue
import pl.cashshare.ui.components.SectionTitle
import pl.cashshare.ui.theme.MoneyColors

@Composable
fun SummaryScreen(onOpenDebt: (Long) -> Unit) {
    val repo = LocalContext.current.repository
    val debts by repo.allDebts.collectAsStateWithLifecycle(initialValue = emptyList())
    val settings by repo.settings.state.collectAsStateWithLifecycle()
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    val active = debts.filter { !it.toDwr().isSettled }
    val currencies = active.map { it.debt.currency }.distinct()
        .sortedWith(compareBy({ it != settings.currency }, { it }))
    val upcoming = active.filter { it.debt.dueDate != null && it.toDwr().remaining > 0 }
        .sortedBy { it.debt.dueDate }
        .take(5)
    val overdueCount = active.count { it.toDwr().isOverdue }

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text(stringResource(R.string.nav_summary), fontWeight = FontWeight.Bold) },
                scrollBehavior = scroll,
            )
        },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 24.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            if (currencies.isEmpty()) {
                item {
                    EmptyState(Icons.Outlined.Insights, stringResource(R.string.all_clear), stringResource(R.string.all_clear_desc))
                }
            }
            items(currencies, key = { it }) { cur ->
                val inCur = active.filter { it.debt.currency == cur }.map { it.toDwr() }
                val iOwe = inCur.filter { it.debt.direction == Direction.I_OWE }.sumOf { it.remaining }
                val owed = inCur.filter { it.debt.direction == Direction.OWED_TO_ME }.sumOf { it.remaining }
                val net = owed - iOwe
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                    shape = MaterialTheme.shapes.extraLarge,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Column(Modifier.padding(20.dp)) {
                        Text("$cur · ${Money.displayName(cur)}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(8.dp))
                        Text(stringResource(R.string.net_balance), style = MaterialTheme.typography.bodyMedium)
                        Text(
                            (if (net > 0) "+" else if (net < 0) "−" else "") + Money.format(kotlin.math.abs(net), cur),
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                net > 0 -> MoneyColors.positive()
                                net < 0 -> MoneyColors.negative()
                                else -> MaterialTheme.colorScheme.onSurface
                            },
                        )
                        Text(
                            stringResource(
                                when {
                                    net > 0 -> R.string.net_positive
                                    net < 0 -> R.string.net_negative
                                    else -> R.string.net_zero
                                },
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                            LabeledValue(stringResource(R.string.tab_i_owe), Money.format(iOwe, cur), MoneyColors.negative())
                            LabeledValue(stringResource(R.string.tab_owed_to_me), Money.format(owed, cur), MoneyColors.positive())
                        }
                    }
                }
            }
            if (overdueCount > 0) {
                item {
                    Text(
                        androidx.compose.ui.res.pluralStringResource(R.plurals.overdue_count, overdueCount, overdueCount),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }
            if (upcoming.isNotEmpty()) {
                item { SectionTitle(stringResource(R.string.upcoming_due)) }
                items(upcoming, key = { "u" + it.debt.id }) { f ->
                    DebtCard(f.toDwr(), onClick = { onOpenDebt(f.debt.id) }, showPerson = f.person.name)
                }
            }
        }
    }
}
