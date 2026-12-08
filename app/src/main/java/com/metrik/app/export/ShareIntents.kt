package com.metrik.app.export

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri

/** Starts other apps; every call returns false instead of crashing when nothing can handle it. */
object ShareIntents {

    private val WHATSAPP_PACKAGES = listOf("com.whatsapp", "com.whatsapp.w4b")

    private fun start(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }

    fun shareFile(context: Context, uri: Uri, mime: String, chooserTitle: String, subject: String): Boolean {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            clipData = ClipData.newRawUri(subject, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return start(context, Intent.createChooser(send, chooserTitle))
    }

    fun viewFile(context: Context, uri: Uri, mime: String): Boolean = start(
        context,
        Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
    )

    /** Opens WhatsApp (or WhatsApp Business) with [text]; falls back to the share sheet. */
    fun whatsApp(context: Context, text: String, chooserTitle: String): Boolean {
        val base = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        return WHATSAPP_PACKAGES.any { start(context, Intent(base).setPackage(it)) } || shareText(context, text, chooserTitle)
    }

    fun shareText(context: Context, text: String, chooserTitle: String): Boolean = start(
        context,
        Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), chooserTitle),
    )
}
