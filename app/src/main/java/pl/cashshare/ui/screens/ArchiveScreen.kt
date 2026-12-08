package pl.cashshare.ui.screens

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pl.cashshare.R
import pl.cashshare.data.isSettled
import pl.cashshare.data.toDwr
import pl.cashshare.repository
import pl.cashshare.ui.components.EmptyState

@Composable
fun ArchiveScreen(onBack: () -> Unit, onOpenDebt: (Long) -> Unit) {
    val repo = LocalContext.current.repository
    val debts by repo.allDebts.collectAsStateWithLifecycle(initialValue = emptyList())
    val settled = debts.filter { it.toDwr().isSettled }
        .sortedByDescending { f -> f.repayments.maxOfOrNull { it.date } ?: f.debt.createdAt }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.archive)) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 24.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            if (settled.isEmpty()) {
                item {
                    EmptyState(Icons.Outlined.Inventory2, stringResource(R.string.archive_empty), stringResource(R.string.archive_empty_desc))
                }
            }
            items(settled, key = { it.debt.id }) { f ->
                DebtCard(f.toDwr(), onClick = { onOpenDebt(f.debt.id) }, showPerson = f.person.name)
            }
        }
    }
}
