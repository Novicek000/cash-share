package pl.cashshare.widget

import android.content.Context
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
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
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
    val label = context.getString(if (direction == Direction.I_OWE) R.string.widget_i_owe else R.string.widget_owed_to_me)

    Column(
        modifier = GlanceModifier.fillMaxSize()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(24.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .clickable(actionStartActivity<MainActivity>()),
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth().clickable(actionRunCallback<ToggleDirectionAction>()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "⇄ $label",
                style = TextStyle(color = GlanceTheme.colors.primary, fontSize = 12.sp, fontWeight = FontWeight.Medium),
                maxLines = 1,
            )
        }
        val compact = size.height < 90.dp
        Text(
            text = totalText,
            style = TextStyle(
                color = GlanceTheme.colors.onSurface,
                fontSize = if (compact || size.width < 160.dp) 18.sp else 24.sp,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = if (compact) 1 else 2,
        )
        if (!compact) {
            Spacer(GlanceModifier.height(6.dp))
            if (rows.isEmpty()) {
                Text(
                    text = context.getString(R.string.widget_empty),
                    style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 13.sp),
                )
            } else {
                // Show progress bars when there is room for at least ~2 rows with bars.
                val bars = size.width >= 160.dp && size.height >= 150.dp
                LazyColumn(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
                    items(rows) { row ->
                        Column(modifier = GlanceModifier.fillMaxWidth().padding(vertical = 3.dp)) {
                            Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = row.name,
                                    style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium),
                                    maxLines = 1,
                                    modifier = GlanceModifier.defaultWeight(),
                                )
                                Spacer(GlanceModifier.width(8.dp))
                                Text(
                                    text = row.amount,
                                    style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 13.sp),
                                    maxLines = 1,
                                )
                            }
                            if (bars) {
                                Spacer(GlanceModifier.height(3.dp))
                                LinearProgressIndicator(
                                    progress = row.progress,
                                    modifier = GlanceModifier.fillMaxWidth().height(5.dp),
                                    color = GlanceTheme.colors.primary,
                                    backgroundColor = GlanceTheme.colors.secondaryContainer,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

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
