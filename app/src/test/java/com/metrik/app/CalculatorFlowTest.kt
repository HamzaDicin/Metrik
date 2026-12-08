package com.metrik.app

import androidx.compose.ui.test.assertCountEquals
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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

/**
 * Drives the real app: opens every calculator from the hub (drawing its
 * diagram and results), then saves a calculation into a new project and
 * checks it in the BOQ, the material list and the cost summary.
 *
 * Runs on Robolectric's default screen: with custom display qualifiers
 * (e.g. xxhdpi) a text field inside a dialog never lets Compose go idle under
 * Robolectric, even in a bare test activity.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CalculatorFlowTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun str(id: Int, vararg args: Any) = rule.activity.getString(id, *args)

    private fun openHub() {
        rule.onNodeWithText(str(R.string.nav_calculators)).performClick()
        rule.waitForIdle()
    }

    private fun openCalculator(type: CalculatorType) {
        rule.onNode(hasScrollToKeyAction()).performScrollToKey(type.name)
        rule.onNodeWithText(str(type.titleRes)).performClick()
        rule.waitForIdle()
    }

    @Test
    fun `every calculator opens and shows results`() {
        openHub()
        CalculatorType.entries.forEach { type ->
            openCalculator(type)
            if (type == CalculatorType.CONVERTER) {
                rule.onNodeWithText(str(R.string.conv_steel)).performScrollTo().performClick()
                rule.onNodeWithText("Ø12").assertExists()
            } else {
                rule.onNodeWithText(str(R.string.action_save_boq)).assertExists()
                rule.onNodeWithText(str(R.string.results_title)).assertExists()
            }
            rule.onNodeWithContentDescription(str(R.string.action_back)).performClick()
            rule.waitForIdle()
        }
    }

    @Test
    fun `invalid input shows an inline error and no results`() {
        openHub()
        openCalculator(CalculatorType.CONCRETE)
        rule.onNode(hasSetTextAction() and hasText(str(R.string.field_length))).performTextReplacement("abc")
        rule.waitForIdle()
        rule.onNodeWithText(str(R.string.err_number)).assertExists()
        rule.onAllNodesWithText(str(R.string.results_title)).assertCountEquals(0)
    }

    @Test
    fun `a calculation saved to a new project appears in its BOQ`() {
        openHub()
        openCalculator(CalculatorType.CONCRETE)
        rule.onNodeWithText(str(R.string.action_save_boq)).performClick()
        rule.waitForIdle()
        rule.onNode(hasSetTextAction() and hasText(str(R.string.field_project_name))).performTextInput("Villa Haramous")
        rule.onNodeWithText(str(R.string.action_save)).performClick()
        rule.waitForIdle()
        rule.waitUntil(5_000) { rule.onAllNodesWithText(str(R.string.saved_to_project, "Villa Haramous")).fetchSemanticsNodes().isNotEmpty() }

        rule.onNodeWithContentDescription(str(R.string.action_back)).performClick()
        rule.onNodeWithText(str(R.string.nav_projects)).performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithText("Villa Haramous").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Villa Haramous").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithText(str(R.string.shape_slab)).fetchSemanticsNodes().isNotEmpty() }

        rule.onNodeWithText(str(R.string.tab_materials), substring = true).performClick()
        rule.waitForIdle()
        rule.onNodeWithText(str(R.string.mat_cement)).assertExists()

        rule.onNodeWithText(str(R.string.tab_costs)).performClick()
        rule.waitForIdle()
        rule.onNodeWithText(str(R.string.cost_total)).assertExists()
    }
}
