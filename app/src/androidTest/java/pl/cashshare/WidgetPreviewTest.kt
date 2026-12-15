package pl.cashshare

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import android.widget.FrameLayout
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.ExperimentalGlanceApi
import androidx.glance.GlanceId
import androidx.glance.GlanceTheme
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.compose
import androidx.glance.appwidget.provideContent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import pl.cashshare.data.Direction
import pl.cashshare.widget.WidgetBody
import pl.cashshare.widget.WidgetData
import pl.cashshare.widget.WidgetRow
import java.io.File

/**
 * Renders the home screen widget at every common size, light and dark, both tabs, into PNGs
 * (pulled by CI from the app's external files dir) so its look can be checked before release.
 */
@OptIn(ExperimentalGlanceApi::class)
@RunWith(AndroidJUnit4::class)
class WidgetPreviewTest {
    private class Preview(val data: WidgetData) : GlanceAppWidget() {
        override val sizeMode = SizeMode.Exact
        override suspend fun provideGlance(context: Context, id: GlanceId) {
            provideContent { GlanceTheme { WidgetBody(data) } }
        }
    }

    private val owed = WidgetData(
        Direction.OWED_TO_ME, "1 950 zł",
        listOf(
            WidgetRow("Paweł Zawiślak", "50 zł", 0.2f, 5000),
            WidgetRow("Internet (2)", "40 zł", 0.5f, 4000),
            WidgetRow("Kasia", "1 200 zł", 0.1f, 120000),
            WidgetRow("Wyjazd w góry (4)", "600 zł", 0.7f, 60000),
            WidgetRow("Tomek", "60 zł", 0.0f, 6000),
        ),
    )
    private val owe = WidgetData(Direction.I_OWE, "2 721,43 zł", listOf(WidgetRow("Paulinka", "2 721,43 zł", 0.35f, 272143)))
    private val empty = WidgetData(Direction.OWED_TO_ME, "0 zł", emptyList())

    // Roughly 2x1, 2x2, 3x1, 3x2, 4x1, 4x2, 3x3, 4x3, 4x4 launcher cells.
    private val sizes = listOf(
        DpSize(130.dp, 70.dp), DpSize(130.dp, 150.dp), DpSize(200.dp, 70.dp), DpSize(200.dp, 150.dp),
        DpSize(270.dp, 80.dp), DpSize(270.dp, 160.dp), DpSize(200.dp, 230.dp), DpSize(270.dp, 240.dp), DpSize(300.dp, 330.dp), DpSize(110.dp, 50.dp), DpSize(350.dp, 420.dp),
    )

    @Test fun renderAllSizes() {
        val instr = InstrumentationRegistry.getInstrumentation()
        val app = instr.targetContext
        val dir = File(app.filesDir, "widget-shots").apply { deleteRecursively(); mkdirs() }
        var count = 0
        for (night in listOf(false, true)) {
            val conf = Configuration(app.resources.configuration).apply {
                uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
                    (if (night) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO)
            }
            val ctx = app.createConfigurationContext(conf)
            for ((label, data) in listOf("owed" to owed, "owe" to owe, "empty" to empty)) {
                for (size in sizes) {
                    if (label != "owed" && size.height > 160.dp) continue
                    val rv = runBlocking { Preview(data).compose(ctx, size = size) }
                    val density = ctx.resources.displayMetrics.density
                    val w = (size.width.value * density).toInt()
                    val h = (size.height.value * density).toInt()
                    val pad = (12 * density).toInt()
                    var bmp: Bitmap? = null
                    instr.runOnMainSync {
                        val parent = FrameLayout(ctx)
                        val view = rv.apply(ctx, parent)
                        parent.addView(view, FrameLayout.LayoutParams(w, h))
                        parent.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
                        parent.layout(0, 0, w, h)
                        val b = Bitmap.createBitmap(w + 2 * pad, h + 2 * pad, Bitmap.Config.ARGB_8888)
                        val c = Canvas(b)
                        c.drawColor(if (night) Color.rgb(28, 24, 58) else Color.rgb(196, 206, 232))
                        c.translate(pad.toFloat(), pad.toFloat())
                        parent.draw(c)
                        bmp = b
                    }
                    val name = "%s_%s_%dx%d.png".format(if (night) "dark" else "light", label, size.width.value.toInt(), size.height.value.toInt())
                    File(dir, name).outputStream().use { bmp!!.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    count++
                }
            }
        }
        assertTrue(count > 0)
    }
}
