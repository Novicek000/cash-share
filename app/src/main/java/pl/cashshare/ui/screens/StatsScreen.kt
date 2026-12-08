package pl.cashshare.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pl.cashshare.R
import pl.cashshare.data.Direction
import pl.cashshare.data.Money
import pl.cashshare.data.MonthStat
import pl.cashshare.data.monthlyStats
import pl.cashshare.data.toDwr
import pl.cashshare.repository
import pl.cashshare.ui.components.EmptyState
import pl.cashshare.ui.components.LabeledValue
import pl.cashshare.ui.components.SectionTitle
import pl.cashshare.ui.theme.MoneyColors
import pl.cashshare.ui.theme.animatedAmount
import pl.cashshare.ui.theme.popIn
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun StatsScreen(onBack: () -> Unit) {
    val repo = LocalContext.current.repository
    val all by repo.allDebts.collectAsStateWithLifecycle(initialValue = emptyList())
    val settings by repo.settings.state.collectAsStateWithLifecycle()
    var direction by rememberSaveable { mutableIntStateOf(Direction.OWED_TO_ME) }
    var months by rememberSaveable { mutableIntStateOf(6) }
    val currencies = all.map { it.debt.currency }.distinct().sortedWith(compareBy({ it != settings.currency }, { it }))
    var currency by rememberSaveable { mutableStateOf<String?>(null) }
    val cur = currency?.takeIf { it in currencies } ?: currencies.firstOrNull() ?: settings.currency

    val stats = monthlyStats(all.map { it.toDwr() }, direction, cur, months)
    val owe = direction == Direction.I_OWE
    val chargedColor = if (owe) MoneyColors.negative() else MaterialTheme.colorScheme.primary
    val repaidColor = if (owe) MaterialTheme.colorScheme.primary else MoneyColors.positive()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.stats)) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(
                top = padding.calculateTopPadding() + 4.dp,
                bottom = padding.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    SegmentedButton(
                        selected = owe,
                        onClick = { direction = Direction.I_OWE },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                        icon = { Icon(Icons.Default.ArrowUpward, null) },
                    ) { Text(stringResource(R.string.tab_i_owe)) }
                    SegmentedButton(
                        selected = !owe,
                        onClick = { direction = Direction.OWED_TO_ME },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                        icon = { Icon(Icons.Default.ArrowDownward, null) },
                    ) { Text(stringResource(R.string.tab_owed_to_me)) }
                }
            }
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 16.dp)) {
                    listOf(6, 12).forEach { m ->
                        FilterChip(
                            selected = months == m,
                            onClick = { months = m },
                            label = { Text(stringResource(R.string.last_months, m)) },
                        )
                    }
                    if (currencies.size > 1) {
                        currencies.forEach { c ->
                            FilterChip(selected = c == cur, onClick = { currency = c }, label = { Text(c) })
                        }
                    }
                }
            }
            if (all.isEmpty()) {
                item { EmptyState(Icons.Outlined.BarChart, stringResource(R.string.stats_empty), stringResource(R.string.stats_empty_desc)) }
                return@LazyColumn
            }
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                    shape = MaterialTheme.shapes.extraLarge,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).popIn(),
                ) {
                    Column(Modifier.padding(24.dp)) {
                        Text(
                            stringResource(if (owe) R.string.stats_title_owe else R.string.stats_title_owed),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(Modifier.height(16.dp))
                        BarChart(stats, chargedColor, repaidColor)
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            Legend(chargedColor, stringResource(if (owe) R.string.stats_borrowed else R.string.stats_lent))
                            Legend(repaidColor, stringResource(if (owe) R.string.stats_i_repaid else R.string.stats_repaid_to_me))
                        }
                    }
                }
            }
            item {
                val charged = animatedAmount(stats.sumOf { it.charged })
                val repaid = animatedAmount(stats.sumOf { it.repaid })
                val forgiven = stats.sumOf { it.forgiven }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                    shape = MaterialTheme.shapes.extraLarge,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).popIn(1),
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(24.dp),
                    ) {
                        LabeledValue(stringResource(if (owe) R.string.stats_borrowed else R.string.stats_lent), Money.format(charged, cur), chargedColor)
                        LabeledValue(stringResource(if (owe) R.string.stats_i_repaid else R.string.stats_repaid_to_me), Money.format(repaid, cur), repaidColor)
                        if (forgiven > 0) LabeledValue(stringResource(R.string.stats_forgiven), Money.format(forgiven, cur))
                    }
                }
            }
            item { SectionTitle(stringResource(R.string.stats_by_month)) }
            stats.reversed().filter { it.charged > 0 || it.repaid > 0 || it.forgiven > 0 }.forEach { m ->
                item(key = m.month.toString()) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp).animateItem(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            m.month.month.getDisplayName(TextStyle.FULL_STANDALONE, Locale.getDefault())
                                .replaceFirstChar { it.titlecase(Locale.getDefault()) } + " " + m.month.year,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f),
                        )
                        Text("+" + Money.format(m.charged, cur), color = chargedColor, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.width(12.dp))
                        Text("−" + Money.format(m.repaid + m.forgiven, cur), color = repaidColor, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun Legend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

/** Two bars per month (new debt vs. paid back) that grow in with a spring. */
@Composable
private fun BarChart(stats: List<MonthStat>, chargedColor: Color, repaidColor: Color) {
    val max = stats.maxOfOrNull { maxOf(it.charged, it.repaid + it.forgiven) }?.coerceAtLeast(1) ?: 1
    val grow = remember(stats.size) { Animatable(0f) }
    LaunchedEffect(stats) {
        grow.snapTo(0f)
        grow.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 120f))
    }
    val grid = MaterialTheme.colorScheme.outlineVariant
    Column {
        Canvas(Modifier.fillMaxWidth().height(180.dp)) {
            val slot = size.width / stats.size
            val barW = (slot * 0.32f).coerceAtMost(28.dp.toPx())
            for (i in 1..3) {
                val y = size.height * i / 4f
                drawLine(grid, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            }
            stats.forEachIndexed { i, m ->
                val cx = slot * i + slot / 2
                val values = listOf(m.charged to chargedColor, (m.repaid + m.forgiven) to repaidColor)
                values.forEachIndexed { j, (v, c) ->
                    val h = size.height * (v.toFloat() / max) * grow.value
                    if (h <= 0f) return@forEachIndexed
                    val x = if (j == 0) cx - barW - 2.dp.toPx() else cx + 2.dp.toPx()
                    drawRoundRect(
                        color = c,
                        topLeft = Offset(x, size.height - h),
                        size = Size(barW, h),
                        cornerRadius = CornerRadius(barW / 2, barW / 2),
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            stats.forEach { m ->
                Text(
                    m.month.month.getDisplayName(TextStyle.SHORT_STANDALONE, Locale.getDefault()),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
