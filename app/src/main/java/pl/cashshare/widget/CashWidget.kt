package pl.cashshare.widget

import android.content.Context
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.RowScope
import androidx.glance.ColorFilter
import androidx.glance.ImageProvider
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import pl.cashshare.MainActivity
import pl.cashshare.R
import pl.cashshare.data.Direction
import pl.cashshare.data.Entry
import pl.cashshare.data.entries
import pl.cashshare.data.Money
import pl.cashshare.data.PersonWithDebts
import pl.cashshare.data.formatJoined
import pl.cashshare.data.overallProgress
import pl.cashshare.data.remainingByCurrency
import pl.cashshare.repository

private val DIRECTION_KEY = intPreferencesKey("direction")

data class WidgetRow(val name: String, val amount: String, val progress: Float, val sortKey: Long)

class CashWidget : GlanceAppWidget() {
    companion object {
        val SMALL = DpSize(110.dp, 50.dp)
        val MEDIUM = DpSize(200.dp, 120.dp)
        val LARGE = DpSize(250.dp, 220.dp)

        suspend fun updateAll(context: Context) {
            val manager = GlanceAppWidgetManager(context)
            val widget = CashWidget()
            manager.getGlanceIds(CashWidget::class.java).forEach { widget.update(context, it) }
        }
    }

    override val sizeMode: SizeMode = SizeMode.Exact

    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = context.repository
        val flow = repo.peopleWithDebts
        provideContent {
            val people by flow.collectAsState(initial = emptyList())
            val settings by repo.settings.state.collectAsState()
            GlanceTheme {
                WidgetContent(people, settings.currency)
            }
        }
    }
}

@Composable
private fun WidgetContent(people: List<PersonWithDebts>, defaultCurrency: String) {
    val prefs = currentState<Preferences>()
    val direction = prefs[DIRECTION_KEY] ?: Direction.OWED_TO_ME
    WidgetBody(widgetData(people, defaultCurrency, direction))
}

/** Everything the widget shows, computed from the database (or given by the preview test). */
data class WidgetData(val direction: Int, val total: String, val rows: List<WidgetRow>)

fun widgetData(people: List<PersonWithDebts>, defaultCurrency: String, direction: Int): WidgetData {
    val rows = people.entries(direction).mapNotNull { e ->
        val byCur = e.debts.remainingByCurrency()
        // Nothing left to pay (e.g. a monthly group that is paid up this month): not shown.
        if (byCur.values.sum() <= 0) return@mapNotNull null
        val name = when (e) {
            is Entry.PersonEntry -> e.person.name
            is Entry.GroupEntry -> e.title + " (" + e.members.size + ")"
        }
        WidgetRow(name, byCur.formatJoined(defaultCurrency), e.debts.overallProgress(), byCur.values.sum())
    }
    val totals = people.flatMap { p -> p.debts.filter { it.debt.direction == direction } }.remainingByCurrency()
    val total = totals.formatJoined(defaultCurrency).ifEmpty { Money.format(0, defaultCurrency) }
    return WidgetData(direction, total, rows)
}

private fun GlanceModifier.shape(res: Int, color: ColorProvider): GlanceModifier =
    background(ImageProvider(res), colorFilter = ColorFilter.tint(color))

@Composable
fun WidgetBody(data: WidgetData) {
    val context = LocalContext.current
    val size = LocalSize.current
    val owe = data.direction == Direction.I_OWE
    val colors = GlanceTheme.colors
    val accent = if (owe) colors.tertiary else colors.primary
    val accentContainer = if (owe) colors.tertiaryContainer else colors.primaryContainer
    val onAccentContainer = if (owe) colors.onTertiaryContainer else colors.onPrimaryContainer
    val openApp = actionStartActivity<MainActivity>()

    if (size.height < 64.dp) {
        TinyWidget(data, accent)
        return
    }
    // Glance keeps at most 10 children per container, so spacing is done with padding and the
    // rows live in their own column.
    val compact = size.height < 110.dp
    val narrow = size.width < 180.dp
    val padH = if (compact) 8.dp else 12.dp
    val padV = if (compact) 6.dp else 12.dp
    val toggleH = if (compact) 26.dp else 34.dp
    val gap = if (compact) 2.dp else 6.dp
    val long = data.total.length > 9
    val totalSp = when { narrow && long -> 18; compact -> 20; narrow -> 22; long && size.width < 230.dp -> 22; else -> 26 }
    val totalH = when { compact -> 26.dp; narrow -> 30.dp; else -> 34.dp }
    val rowGap = 6.dp
    val footer = !compact && size.height >= 180.dp
    val footerH = 30.dp
    val avail = size.height - padV * 2 - toggleH - gap - totalH - rowGap - (if (footer) footerH + rowGap else 0.dp)
    fun fitting(rowH: Float) = if (compact) 0 else ((avail.value + rowGap.value) / (rowH + rowGap.value)).toInt().coerceIn(0, 8)
    val fitPlain = fitting(36f)
    val fitBars = fitting(46f)
    // Progress bars only when they don't push a row out.
    val bars = !narrow && fitBars > 0 && fitBars >= minOf(data.rows.size, fitPlain)
    val rowH = if (bars) 46.dp else 36.dp
    val shown = data.rows.take(if (bars) fitBars else fitPlain)
    val hidden = data.rows.size - shown.size

    Column(
        modifier = GlanceModifier.fillMaxSize()
            .shape(R.drawable.widget_round_28, colors.widgetBackground)
            .padding(horizontal = padH, vertical = padV),
    ) {
        // Each half sets its own direction (a double tap never flips it back) and has a solid
        // background either way, so the unselected label always stays readable.
        Row(
            modifier = GlanceModifier.fillMaxWidth().height(toggleH)
                .shape(R.drawable.widget_round_pill, colors.surfaceVariant)
                .padding(3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val fs = if (narrow) 11 else 13
            Segment(context.getString(R.string.widget_owed_to_me), !owe, colors.primary, colors.onPrimary, Direction.OWED_TO_ME, fs)
            Segment(context.getString(R.string.widget_i_owe), owe, colors.tertiary, colors.onTertiary, Direction.I_OWE, fs)
        }
        Box(
            modifier = GlanceModifier.fillMaxWidth().height(totalH + gap).padding(top = gap).clickable(openApp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = data.total,
                style = TextStyle(color = accent, fontSize = totalSp.sp, fontWeight = FontWeight.Bold),
                maxLines = 1,
            )
        }
        if (!compact) {
            Column(modifier = GlanceModifier.fillMaxWidth().padding(top = rowGap)) {
                if (data.rows.isEmpty()) {
                    Text(
                        text = context.getString(R.string.widget_empty),
                        style = TextStyle(color = colors.onSurfaceVariant, fontSize = 14.sp),
                        modifier = GlanceModifier.clickable(openApp),
                    )
                }
                shown.forEachIndexed { i, row ->
                    Box(modifier = GlanceModifier.fillMaxWidth().padding(top = if (i > 0) rowGap else 0.dp)) {
                        WidgetRowView(row, rowH, bars, narrow, accent, accentContainer, onAccentContainer, openApp)
                    }
                }
            }
            if (footer) {
                Spacer(GlanceModifier.defaultWeight())
                Row(
                    modifier = GlanceModifier.fillMaxWidth().height(footerH),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val add = Intent(context, MainActivity::class.java)
                        .setAction(if (owe) MainActivity.ACTION_ADD_I_OWE else MainActivity.ACTION_ADD_OWED)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    Box(
                        modifier = GlanceModifier.height(footerH)
                            .shape(R.drawable.widget_round_pill, accentContainer)
                            .padding(horizontal = 14.dp)
                            .clickable(actionStartActivity(add)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "+  " + context.getString(R.string.widget_add),
                            style = TextStyle(color = onAccentContainer, fontSize = 13.sp, fontWeight = FontWeight.Bold),
                            maxLines = 1,
                        )
                    }
                    Spacer(GlanceModifier.defaultWeight())
                    if (hidden > 0) {
                        Text(
                            text = context.getString(R.string.widget_more, hidden),
                            style = TextStyle(color = colors.onSurfaceVariant, fontSize = 13.sp, fontWeight = FontWeight.Medium),
                            maxLines = 1,
                            modifier = GlanceModifier.clickable(openApp),
                        )
                    }
                }
            }
        }
    }
}

/** 1-cell-high widget: direction label (tap to switch) above the total. */
@Composable
private fun TinyWidget(data: WidgetData, accent: ColorProvider) {
    val context = LocalContext.current
    val owe = data.direction == Direction.I_OWE
    val other = if (owe) Direction.OWED_TO_ME else Direction.I_OWE
    Column(
        modifier = GlanceModifier.fillMaxSize()
            .shape(R.drawable.widget_round_28, GlanceTheme.colors.widgetBackground)
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clickable(actionRunCallback<SetDirectionAction>(actionParametersOf(TARGET_KEY to other))),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "⇄ " + context.getString(if (owe) R.string.widget_i_owe else R.string.widget_owed_to_me),
            style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 11.sp, fontWeight = FontWeight.Medium),
            maxLines = 1,
        )
        Text(
            text = data.total,
            style = TextStyle(color = accent, fontSize = if (data.total.length > 9) 16.sp else 18.sp, fontWeight = FontWeight.Bold),
            maxLines = 1,
        )
    }
}

@Composable
private fun WidgetRowView(
    row: WidgetRow,
    rowH: androidx.compose.ui.unit.Dp,
    bars: Boolean,
    narrow: Boolean,
    accent: ColorProvider,
    accentContainer: ColorProvider,
    onAccentContainer: ColorProvider,
    openApp: androidx.glance.action.Action,
) {
    val colors = GlanceTheme.colors
    Row(
        modifier = GlanceModifier.fillMaxWidth().height(rowH)
            .shape(R.drawable.widget_round_18, colors.surfaceVariant)
            .padding(horizontal = 8.dp)
            .clickable(openApp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!narrow) {
            Box(
                modifier = GlanceModifier.size(26.dp).shape(R.drawable.widget_circle, accentContainer),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = row.name.trim().take(1).uppercase(),
                    style = TextStyle(color = onAccentContainer, fontSize = 12.sp, fontWeight = FontWeight.Bold),
                )
            }
            Spacer(GlanceModifier.width(8.dp))
        }
        Column(modifier = GlanceModifier.defaultWeight(), verticalAlignment = Alignment.CenterVertically) {
            Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = row.name,
                    style = TextStyle(color = colors.onSurface, fontSize = if (narrow) 13.sp else 14.sp, fontWeight = FontWeight.Medium),
                    maxLines = 1,
                    modifier = GlanceModifier.defaultWeight(),
                )
                Text(
                    text = row.amount,
                    style = TextStyle(color = colors.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    modifier = GlanceModifier.padding(start = 6.dp),
                )
            }
            if (bars) {
                Spacer(GlanceModifier.height(5.dp))
                LinearProgressIndicator(
                    progress = row.progress,
                    modifier = GlanceModifier.fillMaxWidth().height(5.dp),
                    color = accent,
                    backgroundColor = colors.widgetBackground,
                )
            }
        }
    }
}

@Composable
private fun RowScope.Segment(text: String, selected: Boolean, bg: ColorProvider, fg: ColorProvider, target: Int, fontSp: Int) {
    Box(
        modifier = GlanceModifier.defaultWeight().fillMaxHeight().padding(horizontal = 1.dp)
            // Always set a background: RemoteViews keep the previous one if it is left out.
            .shape(R.drawable.widget_round_pill, if (selected) bg else GlanceTheme.colors.surfaceVariant)
            .clickable(actionRunCallback<SetDirectionAction>(actionParametersOf(TARGET_KEY to target))),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = TextStyle(
                color = if (selected) fg else GlanceTheme.colors.onSurfaceVariant,
                fontSize = fontSp.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            maxLines = 1,
        )
    }
}

private val TARGET_KEY = ActionParameters.Key<Int>("target")

class SetDirectionAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val target = parameters[TARGET_KEY] ?: Direction.OWED_TO_ME
        updateAppWidgetState(context, glanceId) { prefs -> prefs[DIRECTION_KEY] = target }
        CashWidget().update(context, glanceId)
    }
}

/** Kept so taps on widgets rendered by 1.0.5 (before the update redraws them) still work. */
class ToggleDirectionAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        updateAppWidgetState(context, glanceId) { prefs ->
            val current = prefs[DIRECTION_KEY] ?: Direction.OWED_TO_ME
            prefs[DIRECTION_KEY] = if (current == Direction.OWED_TO_ME) Direction.I_OWE else Direction.OWED_TO_ME
        }
        CashWidget().update(context, glanceId)
    }
}

class CashWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CashWidget()
}
