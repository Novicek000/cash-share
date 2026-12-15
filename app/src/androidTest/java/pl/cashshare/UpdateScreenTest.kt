package pl.cashshare

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import pl.cashshare.ui.screens.UpdateScreen
import pl.cashshare.ui.theme.CashShareTheme
import pl.cashshare.util.UpdateInfo
import pl.cashshare.util.UpdateStatus
import pl.cashshare.util.Updates

/** The full-screen update page shows the version, what's new and each download/install state. */
@RunWith(AndroidJUnit4::class)
class UpdateScreenTest {
    @get:Rule val rule = createComposeRule()

    private val info = UpdateInfo(
        version = "9.9.9",
        apkUrl = "https://example.invalid/CashShare-9.9.9.apk",
        pageUrl = "https://example.invalid",
        notes = "## en\n- Group SMS reminders\n- Prettier widget\n## pl\n- Grupowy SMS\n",
    )

    @Test fun showsNotesAndStates() {
        Updates.setStatus(UpdateStatus.Idle)
        rule.setContent { CashShareTheme { UpdateScreen(info) } }
        rule.onNodeWithTag("updateScreen").assertIsDisplayed()
        rule.onNodeWithText("Group SMS reminders", substring = true).assertExists()
        rule.onNodeWithText("Prettier widget", substring = true).assertExists()
        rule.onNodeWithTag("updateNow").assertIsDisplayed()

        rule.runOnIdle { Updates.setStatus(UpdateStatus.Downloading(0.42f)) }
        rule.waitUntil(5_000) { rule.onAllNodes(androidx.compose.ui.test.hasText("42%", substring = true)).fetchSemanticsNodes().isNotEmpty() }

        rule.runOnIdle { Updates.setStatus(UpdateStatus.Installing) }
        rule.waitUntil(5_000) { rule.onAllNodes(androidx.compose.ui.test.hasText("Installing", substring = true)).fetchSemanticsNodes().isNotEmpty() }

        rule.runOnIdle { Updates.setStatus(UpdateStatus.Failed) }
        rule.waitUntil(5_000) { rule.onAllNodes(androidx.compose.ui.test.hasText("Try again")).fetchSemanticsNodes().isNotEmpty() }
        rule.runOnIdle { Updates.setStatus(UpdateStatus.Idle) }
    }
}
