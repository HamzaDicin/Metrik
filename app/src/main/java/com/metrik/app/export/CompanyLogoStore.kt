package com.metrik.app.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.graphics.scale
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.roundToInt

/** Copies the chosen logo into private storage as a PNG no larger than [MAX_SIDE] px. */
@Singleton
class CompanyLogoStore @Inject constructor(@ApplicationContext private val context: Context) {

    private val dir get() = File(context.filesDir, "company").apply { mkdirs() }

    /** Returns the stored file path, or null if the image cannot be read. Call off the main thread. */
    fun import(uri: Uri): String? = runCatching {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE) sample *= 2
        val decoded = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return null
        val scale = minOf(1f, MAX_SIDE.toFloat() / max(decoded.width, decoded.height))
        val bmp = if (scale < 1f) decoded.scale((decoded.width * scale).roundToInt().coerceAtLeast(1), (decoded.height * scale).roundToInt().coerceAtLeast(1))
            .also { if (it !== decoded) decoded.recycle() } else decoded
        // A new name each time, so image caches never show the previous logo.
        val file = File(dir, "logo_${System.currentTimeMillis()}.png")
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
        file.absolutePath
    }.getOrNull()

    /** Deletes every stored logo except [keep]. */
    fun clean(keep: String?) {
        dir.listFiles()?.forEach { if (it.absolutePath != keep) it.delete() }
    }

    companion object {
        const val MAX_SIDE = 600
    }
}
