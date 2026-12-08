package com.metrik.app

import android.content.Intent
import android.net.Uri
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
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollAction
import androidx.core.content.IntentCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.metrik.app.ui.calculators.titleRes
import com.metrik.domain.model.CalculatorType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.GraphicsMode

/**
 * Saves a calculation into a new project, fills in the company profile, then
 * exports the project as CSV and as a WhatsApp summary and checks what is
 * handed to the other app.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ExportFlowTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun str(id: Int, vararg args: Any) = rule.activity.getString(id, *args)

    private fun waitFor(text: String, substring: Boolean = false) =
        rule.waitUntil(5_000) { rule.onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty() }

    private fun createProjectWithSlab(name: String) {
        rule.onNodeWithText(str(R.string.nav_calculators)).performClick()
        rule.waitForIdle()
        rule.onNode(hasScrollToKeyAction()).performScrollToKey(CalculatorType.CONCRETE.name)
        rule.onNodeWithText(str(CalculatorType.CONCRETE.titleRes)).performClick()
        rule.waitForIdle()
        rule.onNodeWithText(str(R.string.action_save_boq)).performClick()
        rule.waitForIdle()
        rule.onNode(hasSetTextAction() and hasText(str(R.string.field_project_name))).performTextInput(name)
        rule.onNodeWithText(str(R.string.action_save)).performClick()
        waitFor(str(R.string.saved_to_project, name))
        rule.onNodeWithContentDescription(str(R.string.action_back)).performClick()
    }

    private fun setUpCompany(name: String) {
        rule.onNodeWithText(str(R.string.nav_settings)).performClick()
        rule.waitForIdle()
        rule.onNodeWithText(str(R.string.company_profile)).performScrollTo().performClick()
        waitFor(str(R.string.company_preview))
        rule.onNode(hasSetTextAction() and hasText(str(R.string.company_name))).performTextInput(name)
        rule.onNode(hasSetTextAction() and hasText(str(R.string.company_phone))).performTextInput("77 12 34 56")
        rule.onNode(hasSetTextAction() and hasText(str(R.string.company_email))).performTextInput("not-an-email")
        rule.waitForIdle()
        rule.onNodeWithText(str(R.string.company_email_invalid)).assertExists()
        rule.onNode(hasSetTextAction() and hasText("not-an-email")).performTextInput(".x@btp.dj")
        rule.waitForIdle()
        // The Save button at the bottom of the form (the top bar has another).
        rule.onNode(hasText(str(R.string.action_save)) and hasAnyAncestor(hasScrollAction())).performScrollTo().performClick()
        // Saving goes back to Settings.
        rule.waitUntil(5_000) { rule.onAllNodesWithText(str(R.string.company_preview)).fetchSemanticsNodes().isEmpty() }
    }

    private fun openProject(name: String) {
        rule.onNodeWithText(str(R.string.nav_projects)).performClick()
        waitFor(name)
        rule.onNodeWithText(name).performClick()
        waitFor(str(R.string.shape_slab))
    }

    private fun export(action: Int): Intent {
        rule.onNodeWithContentDescription(str(R.string.action_export)).performClick()
        waitFor(str(action))
        rule.onNodeWithText(str(action)).performScrollTo().performClick()
        val app = shadowOf(rule.activity.application)
        var intent: Intent? = null
        rule.waitUntil(5_000) {
            intent = shadowOf(rule.activity).nextStartedActivity ?: app.nextStartedActivity
            intent != null
        }
        return intent!!
    }

    @Test
    fun `a project is shared as CSV and as a WhatsApp summary`() {
        setUpCompany("BTP Corne")
        createProjectWithSlab("Villa Export")
        openProject("Villa Export")

        // CSV: a chooser wrapping ACTION_SEND with a readable content:// file.
        val chooser = export(R.string.export_csv_share)
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        val send = IntentCompat.getParcelableExtra(chooser, Intent.EXTRA_INTENT, Intent::class.java)!!
        assertEquals(Intent.ACTION_SEND, send.action)
        assertEquals("text/csv", send.type)
        assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        val uri = IntentCompat.getParcelableExtra(send, Intent.EXTRA_STREAM, Uri::class.java)
        assertNotNull(uri)
        assertEquals("content", uri!!.scheme)
        val csv = rule.activity.contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) }
        assertTrue(csv, csv.startsWith("﻿" + str(R.string.rpt_title_estimate) + ",Villa Export"))
        assertTrue(csv, csv.contains("BTP Corne"))
        assertTrue(csv, csv.contains(str(R.string.mat_cement) + ","))

        // WhatsApp: plain text straight to the WhatsApp package.
        val wa = export(R.string.export_whatsapp)
        assertEquals(Intent.ACTION_SEND, wa.action)
        assertEquals("com.whatsapp", wa.`package`)
        val text = wa.getStringExtra(Intent.EXTRA_TEXT)!!
        assertTrue(text, text.startsWith("*" + str(R.string.rpt_title_estimate) + ": Villa Export*"))
        assertTrue(text, text.contains("BTP Corne · 77 12 34 56"))
    }
}
