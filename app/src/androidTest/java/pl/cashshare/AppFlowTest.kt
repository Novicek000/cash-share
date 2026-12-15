package pl.cashshare

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** End-to-end check of the main flows on a real device or emulator (English locale). */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class AppFlowTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun tagStarts(prefix: String) = SemanticsMatcher("testTag starts with $prefix") {
        it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith(prefix) == true
    }

    private val timeout = 15_000L

    private fun finishOnboarding() {
        rule.waitForIdle()
        if (rule.onAllNodesWithTag("get_started").fetchSemanticsNodes().isNotEmpty()) {
            rule.onNodeWithTag("get_started").performScrollTo().performClick()
        }
        rule.waitUntilAtLeastOneExists(hasTestTag("add_debt"), timeout)
    }

    private fun addDebt(people: List<String>, title: String, amount: String) {
        rule.onNodeWithTag("add_debt").performClick()
        rule.waitUntilAtLeastOneExists(hasTestTag("person_field"), timeout)
        people.forEachIndexed { i, name ->
            rule.onNodeWithTag("person_field").performTextInput(name)
            // Every name but the last is confirmed with the keyboard; the last one stays typed.
            if (i < people.lastIndex) rule.onNodeWithTag("person_field").performImeAction()
        }
        rule.onNodeWithTag("title_0").performScrollTo().performTextInput(title)
        rule.onNodeWithTag("amount_0").performScrollTo().performTextInput(amount)
        // The keyboard is still closing and resizing the form here; let layout settle before
        // tapping Save, otherwise the tap can land where the button was a frame earlier.
        rule.waitForIdle()
        rule.onNodeWithTag("save").performScrollTo()
        rule.waitForIdle()
        rule.onNodeWithTag("save").assertIsEnabled().performClick()
        rule.waitUntilAtLeastOneExists(hasTestTag("add_debt"), timeout)
    }

    @Test
    fun addSwipeDeleteRestoreAndEditGroup() {
        finishOnboarding()

        // Single person debt
        addDebt(listOf("Anna Test"), "Pizza", "50")
        rule.waitUntilAtLeastOneExists(hasText("Anna Test"), timeout)

        // Swipe left -> delete -> confirm -> restore
        val entry = tagStarts("entry_p") and androidx.compose.ui.test.hasAnyDescendant(hasText("Anna Test"))
        rule.onNode(entry).performTouchInput { swipeLeft() }
        rule.waitForIdle()
        rule.onNode(tagStarts("delete_p")).performClick()
        rule.onNodeWithTag("confirm_delete").performClick()
        rule.waitUntilDoesNotExist(hasText("Anna Test"), timeout)
        rule.waitUntilAtLeastOneExists(hasText("Restore last deleted"), timeout)
        rule.onNodeWithText("Restore last deleted").performClick()
        rule.waitUntilAtLeastOneExists(hasText("Anna Test"), timeout)

        // Debt shared by two people shows as one entry
        addDebt(listOf("Ola Test", "Ewa Test"), "Internet", "60")
        rule.waitUntilExactlyOneExists(tagStarts("entry_g"), timeout)
        rule.onNode(tagStarts("entry_g")).assertExistsCompat()

        // Swipe left -> edit the group
        rule.onNode(tagStarts("entry_g")).performTouchInput { swipeLeft() }
        rule.waitForIdle()
        rule.onNode(tagStarts("edit_g")).performClick()
        rule.waitUntilAtLeastOneExists(hasTestTag("title_0") and hasText("Internet"), timeout)
        rule.onNodeWithTag("title_0").performTextReplacement("Internet+TV")
        rule.onNodeWithTag("save").performScrollTo().performClick()
        rule.waitUntilAtLeastOneExists(hasText("Internet+TV", substring = true), timeout)
        rule.waitUntilExactlyOneExists(tagStarts("entry_g"), timeout)

        // Search filters the list
        rule.onNodeWithContentDescription("Search").performClick()
        rule.waitUntilAtLeastOneExists(hasTestTag("search_field"), timeout)
        rule.onNodeWithTag("search_field").performTextInput("Pizza")
        rule.waitUntilDoesNotExist(tagStarts("entry_g"), timeout)
        rule.waitUntilAtLeastOneExists(hasText("Anna Test"), timeout)
        rule.onNodeWithTag("search_field").performTextReplacement("zzzz")
        rule.waitUntilAtLeastOneExists(hasText("Nothing found"), timeout)
        rule.onNodeWithContentDescription("Search").performClick()
        rule.waitUntilExactlyOneExists(tagStarts("entry_g"), timeout)

        // Statistics screen opens from Summary
        rule.onNodeWithText("Summary").performClick()
        rule.waitUntilAtLeastOneExists(hasText("Statistics"), timeout)
        rule.onNodeWithText("Statistics").performClick()
        rule.waitUntilAtLeastOneExists(hasText("Last 6 months"), timeout)
        rule.onNodeWithContentDescription("Back").performClick()

        // Theme can be switched
        rule.waitUntilAtLeastOneExists(hasText("Settings"), timeout)
        rule.onNodeWithText("Settings").performClick()
        rule.waitUntilAtLeastOneExists(hasText("Dark"), timeout)
        rule.onNodeWithText("Dark").performClick()
        rule.onNodeWithText("System").performClick()
        rule.waitUntilAtLeastOneExists(hasText("Theme"), timeout)
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.assertExistsCompat() = assertExists()
}
