package com.metrik.app.export

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.content.FileProvider
import com.metrik.domain.export.CsvWriter
import com.metrik.domain.export.ReportDocument
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max

enum class ExportFormat(val extension: String, val mime: String) {
    PDF("pdf", "application/pdf"),
    CSV("csv", "text/csv"),
}

/**
 * Writes exports to the app's cache (shared through a FileProvider, so no
 * storage permission is needed) or to a document the user picked.
 */
@Singleton
class ExportFiles @Inject constructor(@ApplicationContext private val context: Context) {

    private val dir get() = File(context.cacheDir, "exports").apply { mkdirs() }

    /** Renders [doc] into bytes. Call off the main thread. */
    fun bytes(doc: ReportDocument, format: ExportFormat): ByteArray = when (format) {
        ExportFormat.CSV -> CsvWriter.write(doc).toByteArray(Charsets.UTF_8)
        ExportFormat.PDF -> java.io.ByteArrayOutputStream().use { out ->
            val logo = doc.company.logoPath?.let(::loadLogo)
            try {
                PdfReportRenderer.writePdf(doc, logo, out)
            } finally {
                logo?.recycle()
            }
            out.toByteArray()
        }
    }

    /** Writes a shareable copy and returns its content:// uri. Older exports are cleared first. */
    fun share(bytes: ByteArray, fileName: String, format: ExportFormat): Uri {
        dir.listFiles()?.forEach { if (System.currentTimeMillis() - it.lastModified() > STALE_MS) it.delete() }
        val file = File(dir, "$fileName.${format.extension}")
        file.writeBytes(bytes)
        return FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    }

    /** Writes into a document the user created with the system file picker. */
    fun saveTo(resolver: ContentResolver, uri: Uri, bytes: ByteArray) {
        val out = resolver.openOutputStream(uri, "wt") ?: throw IOException("Cannot open $uri")
        out.use { it.write(bytes) }
    }

    private fun loadLogo(path: String): Bitmap? = runCatching {
        val f = File(path)
        if (!f.isFile) return null
        // Downsample very large files; the logo is printed at most ~150 pt wide.
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 600) sample *= 2
        BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
    }.getOrNull()

    private companion object {
        const val STALE_MS = 24 * 60 * 60 * 1000L
    }
}
