package pl.cashshare.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.Dp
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
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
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
    val context = LocalContext.current
    val prefs = currentState<Preferences>()
    val direction = prefs[DIRECTION_KEY] ?: Direction.OWED_TO_ME
    val size = LocalSize.current
    val owe = direction == Direction.I_OWE

    val rows = people.entries(direction).map { e ->
        val byCur = e.debts.remainingByCurrency()
        val name = when (e) {
            is Entry.PersonEntry -> e.person.name
            is Entry.GroupEntry -> e.title + " (" + e.members.size + ")"
        }
        WidgetRow(name, byCur.formatJoined(defaultCurrency), e.debts.overallProgress(), byCur.values.sum())
    }
    val totals = people.flatMap { p -> p.debts.filter { it.debt.direction == direction } }.remainingByCurrency()
    val totalText = totals.formatJoined(defaultCurrency)
    val accent = if (owe) GlanceTheme.colors.tertiary else GlanceTheme.colors.primary
    val accentContainer = if (owe) GlanceTheme.colors.tertiaryContainer else GlanceTheme.colors.primaryContainer
    val onAccentContainer = if (owe) GlanceTheme.colors.onTertiaryContainer else GlanceTheme.colors.onPrimaryContainer
    val openApp = actionStartActivity<MainActivity>()

    val compact = size.height < 100.dp
    val narrow = size.width < 180.dp

    Column(
        modifier = GlanceModifier.fillMaxSize()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(28.dp)
            .padding(horizontal = 12.dp, vertical = if (compact) 6.dp else 12.dp),
    ) {
        // Toggle: each half sets its own direction, so a double tap never flips it back,
        // and both are big, separate tap targets (no clickable parent swallowing the tap).
        Row(
            modifier = GlanceModifier.fillMaxWidth()
                .background(GlanceTheme.colors.surfaceVariant)
                .cornerRadius(18.dp)
                .padding(3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Segment(
                text = context.getString(R.string.widget_owed_to_me),
                selected = !owe,
                bg = GlanceTheme.colors.primary,
                fg = GlanceTheme.colors.onPrimary,
                target = Direction.OWED_TO_ME,
                height = if (compact) 28.dp else 34.dp,
                modifier = GlanceModifier.defaultWeight(),
            )
            Spacer(GlanceModifier.width(3.dp))
            Segment(
                text = context.getString(R.string.widget_i_owe),
                selected = owe,
                bg = GlanceTheme.colors.tertiary,
                fg = GlanceTheme.colors.onTertiary,
                target = Direction.I_OWE,
                height = if (compact) 28.dp else 34.dp,
                modifier = GlanceModifier.defaultWeight(),
            )
        }

        Column(modifier = GlanceModifier.fillMaxWidth().defaultWeight().clickable(openApp)) {
            Spacer(GlanceModifier.height(if (compact) 2.dp else 10.dp))
            Text(
                text = totalText,
                style = TextStyle(
                    color = accent,
                    fontSize = if (compact || narrow) 20.sp else 28.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = if (compact) 1 else 2,
            )
            if (!compact) {
                Spacer(GlanceModifier.height(8.dp))
                if (rows.isEmpty()) {
                    Text(
                        text = context.getString(R.string.widget_empty),
                        style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 14.sp),
                    )
                } else {
                    val bars = !narrow && size.height >= 160.dp
                    val avatars = !narrow
                    LazyColumn(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
                        items(rows) { row ->
                            Column(
                                modifier = GlanceModifier.fillMaxWidth().padding(bottom = 6.dp).clickable(openApp),
                            ) {
                                Row(
                                    modifier = GlanceModifier.fillMaxWidth()
                                        .background(GlanceTheme.colors.surface)
                                        .cornerRadius(16.dp)
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (avatars) {
                                        Box(
                                            modifier = GlanceModifier.size(30.dp).background(accentContainer).cornerRadius(15.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = row.name.trim().take(1).uppercase(),
                                                style = TextStyle(color = onAccentContainer, fontSize = 14.sp, fontWeight = FontWeight.Bold),
                                            )
                                        }
                                        Spacer(GlanceModifier.width(8.dp))
                                    }
                                    Column(modifier = GlanceModifier.defaultWeight()) {
                                        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = row.name,
                                                style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium),
                                                maxLines = 1,
                                                modifier = GlanceModifier.defaultWeight(),
                                            )
                                            Spacer(GlanceModifier.width(6.dp))
                                            Text(
                                                text = row.amount,
                                                style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Bold),
                                                maxLines = 1,
                                            )
                                        }
                                        if (bars) {
                                            Spacer(GlanceModifier.height(4.dp))
                                            LinearProgressIndicator(
                                                progress = row.progress,
                                                modifier = GlanceModifier.fillMaxWidth().height(6.dp).cornerRadius(3.dp),
                                                color = accent,
                                                backgroundColor = GlanceTheme.colors.surfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Segment(
    text: String,
    selected: Boolean,
    bg: ColorProvider,
    fg: ColorProvider,
    target: Int,
    height: Dp,
    modifier: GlanceModifier,
) {
    var m = modifier.height(height).cornerRadius(15.dp)
    if (selected) m = m.background(bg)
    Box(
        modifier = m.clickable(actionRunCallback<SetDirectionAction>(actionParametersOf(TARGET_KEY to target))),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = TextStyle(
                color = if (selected) fg else GlanceTheme.colors.onSurfaceVariant,
                fontSize = 12.sp,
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
