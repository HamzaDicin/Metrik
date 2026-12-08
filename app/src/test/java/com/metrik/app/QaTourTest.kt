package com.metrik.app

import androidx.compose.ui.test.hasScrollToKeyAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.metrik.app.ui.calculators.titleRes
import com.metrik.domain.model.CalculatorType
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * QA walk through every screen in French, dark theme and 130 % text: catches
 * crashes, missing translations that throw, and layouts that break with
 * large fonts. Also checks that typed input survives an activity recreation
 * (rotation, language or theme change).
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "fr-night")
class QaTourTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Before
    fun largeText() = RuntimeEnvironment.setFontScale(1.3f)

    private fun str(id: Int, vararg args: Any) = rule.activity.getString(id, *args)

    private fun waitFor(text: String) =
        rule.waitUntil(5_000) { rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    private fun back() {
        rule.onNodeWithContentDescription(str(R.string.action_back)).performClick()
        rule.waitForIdle()
    }

    @Test
    fun `every screen opens in French, dark, with large text`() {
        assertEquals("fr", rule.activity.resources.configuration.locales[0].language)

        // Calculators: open each one.
        rule.onNodeWithText(str(R.string.nav_calculators)).performClick()
        CalculatorType.entries.forEach { t ->
            rule.onNode(hasScrollToKeyAction()).performScrollToKey(t.name)
            rule.onNodeWithText(str(t.titleRes)).performClick()
            rule.waitForIdle()
            back()
        }

        // Projects: create one through the editor.
        rule.onNodeWithText(str(R.string.nav_projects)).performClick()
        rule.onNodeWithContentDescription(str(R.string.project_new)).performClick()
        waitFor(str(R.string.field_project_name))
        rule.onNode(hasSetTextAction() and hasText(str(R.string.field_project_name))).performTextInput("Immeuble Héron")
        rule.onNodeWithText(str(R.string.action_save)).performScrollTo().performClick()
        waitFor(str(R.string.tab_boq))
        listOf(R.string.tab_materials, R.string.tab_costs, R.string.tab_boq).forEach {
            rule.onNodeWithText(str(it), substring = true).performClick()
            rule.waitForIdle()
        }
        rule.onNodeWithContentDescription(str(R.string.action_export)).performClick()
        waitFor(str(R.string.export_pdf_share))
        rule.onNodeWithText(str(R.string.export_include_prices)).performClick()
        waitFor(str(R.string.export_include_prices_off))
        rule.onNodeWithText(str(R.string.action_set_up)).performClick()
        waitFor(str(R.string.company_preview))
        back()
        rule.onNodeWithContentDescription(str(R.string.price_book)).performClick()
        rule.waitForIdle()
        back()
        back()

        // Settings and its sub-screens.
        rule.onNodeWithText(str(R.string.nav_settings)).performClick()
        listOf(R.string.price_book, R.string.custom_currencies, R.string.company_profile).forEach {
            rule.onNodeWithText(str(it)).performScrollTo().performClick()
            rule.waitForIdle()
            back()
        }
        rule.onNodeWithText(str(R.string.nav_home)).performClick()
        waitFor("Immeuble Héron")
    }

    @Test
    fun `typed calculator input survives an activity recreation`() {
        rule.onNodeWithText(str(R.string.nav_calculators)).performClick()
        rule.onNode(hasScrollToKeyAction()).performScrollToKey(CalculatorType.CONCRETE.name)
        rule.onNodeWithText(str(CalculatorType.CONCRETE.titleRes)).performClick()
        rule.waitForIdle()
        rule.onNode(hasSetTextAction() and hasText(str(R.string.field_length))).performTextReplacement("7,25")
        rule.waitForIdle()
        rule.activityRule.scenario.recreate()
        rule.waitForIdle()
        rule.onNode(hasSetTextAction() and hasText("7,25")).assertExists()
    }
}
