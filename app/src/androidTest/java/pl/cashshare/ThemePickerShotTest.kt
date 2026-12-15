package pl.cashshare

import android.content.res.Configuration
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import pl.cashshare.ui.screens.ThemePicker
import pl.cashshare.ui.theme.CashShareTheme
import java.io.File
import java.util.Locale

/** Renders the theme picker in the languages with the longest labels at phone widths, for review. */
@RunWith(AndroidJUnit4::class)
class ThemePickerShotTest {
    @get:Rule val rule = createComposeRule()

    private val cases = listOf("pl", "de", "uk", "fr", "hi").flatMap { l -> listOf(l to 320, l to 411) }

    @Test fun renderLanguages() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val dir = File(app.filesDir, "widget-shots").apply { mkdirs() }
        val state = androidx.compose.runtime.mutableStateOf(cases.first())
        rule.setContent {
            val (lang, width) = state.value
            val conf = Configuration(app.resources.configuration).apply { setLocale(Locale.forLanguageTag(lang)) }
            val ctx = app.createConfigurationContext(conf)
            CompositionLocalProvider(LocalContext provides ctx, LocalConfiguration provides conf) {
                CashShareTheme {
                    Box(Modifier.width(width.dp).background(MaterialTheme.colorScheme.surface).testTag("shot")) {
                        ThemePicker(themeMode = 0) {}
                    }
                }
            }
        }
        for (c in cases) {
            rule.runOnIdle { state.value = c }
            rule.waitForIdle()
            val bmp = rule.onNodeWithTag("shot").captureToImage().asAndroidBitmap()
            File(dir, "theme_${c.first}_${c.second}.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
