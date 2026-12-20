package com.buffy.keys

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * The chosen background picture is copied into this app's private files folder,
 * so the keyboard needs no storage permission and no access to the original.
 * A newly picked picture waits in a pending file until the fit editor's Apply
 * is tapped; Cancel deletes it and keeps the old picture untouched.
 */
object BackgroundImage {
    const val FILE_NAME = "keyboard_bg.jpg"
    const val PENDING_FILE_NAME = "keyboard_bg_pending.jpg"
    private const val MAX_SIDE = 2000
    private const val JPEG_QUALITY = 86

    fun file(context: Context): File = File(context.filesDir, FILE_NAME)

    fun pendingFile(context: Context): File = File(context.filesDir, PENDING_FILE_NAME)

    fun hasPicture(context: Context): Boolean {
        val file = file(context)
        return file.isFile && file.length() > 0L
    }

    fun hasPendingPicture(context: Context): Boolean {
        val file = pendingFile(context)
        return file.isFile && file.length() > 0L
    }

    fun load(context: Context): Bitmap? = loadFile(file(context))

    fun loadPending(context: Context): Bitmap? = loadFile(pendingFile(context))

    private fun loadFile(file: File): Bitmap? {
        if (!file.isFile || file.length() <= 0L) return null
        return runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
    }

    /** Copies and shrinks a picked image into [dest]. Returns true when it was saved. */
    fun importFromUri(context: Context, uri: Uri, dest: File = file(context)): Boolean {
        val bitmap = decode(context, uri) ?: return false
        val tmp = File(context.filesDir, "${dest.name}.tmp")
        return try {
            FileOutputStream(tmp).use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)) {
                    throw IllegalStateException("JPEG encode failed")
                }
            }
            if (dest.exists()) dest.delete()
            if (!tmp.renameTo(dest)) {
                tmp.copyTo(dest, overwrite = true)
                tmp.delete()
            }
            bitmap.recycle()
            true
        } catch (_: Throwable) {
            tmp.delete()
            if (!bitmap.isRecycled) bitmap.recycle()
            false
        }
    }

    /** Moves the pending picture over the old one after the fit editor's Apply. */
    fun commitPending(context: Context): Boolean {
        val pending = pendingFile(context)
        if (!pending.isFile || pending.length() <= 0L) return false
        val dest = file(context)
        if (dest.exists()) dest.delete()
        if (!pending.renameTo(dest)) {
            pending.copyTo(dest, overwrite = true)
            pending.delete()
        }
        return true
    }

    fun discardPending(context: Context) {
        val pending = pendingFile(context)
        if (pending.exists()) pending.delete()
    }

    fun delete(context: Context) {
        val file = file(context)
        if (file.exists()) file.delete()
        discardPending(context)
    }

    private fun decode(context: Context, uri: Uri): Bitmap? {
        return try {
            if (Build.VERSION.SDK_INT >= 28) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val width = info.size.width
                    val height = info.size.height
                    val longSide = max(width, height)
                    if (longSide > MAX_SIDE) {
                        val scale = MAX_SIDE.toFloat() / longSide
                        decoder.setTargetSize(
                            max(1, (width * scale).roundToInt()),
                            max(1, (height * scale).roundToInt()),
                        )
                    }
                }
            } else {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: return null
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
                var sample = 1
                while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE) sample *= 2
                val options = BitmapFactory.Options().apply { inSampleSize = sample }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
            }
        } catch (_: Throwable) {
            null
        }
    }
}
