package com.buffy.keys

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.buffy.keys.core.KeyboardSettings
import com.buffy.keys.core.PictureFit
import kotlin.math.max

/**
 * Draws the background picture with the saved fit: zoom, turn and position.
 * The real keyboard and the previews all use this, so they match.
 */
object PictureLayer {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val dst = RectF()

    fun draw(
        canvas: Canvas,
        bitmap: Bitmap,
        left: Float,
        top: Float,
        width: Float,
        height: Float,
        settings: KeyboardSettings,
        alphaPercent: Int,
    ) {
        val alpha = alphaPercent.coerceIn(0, 100)
        if (alpha <= 0 || width <= 0f || height <= 0f) return
        val bw = bitmap.width.toFloat()
        val bh = bitmap.height.toFloat()
        if (bw <= 0f || bh <= 0f) return

        val zoom = PictureFit.clampZoom(settings.pictureZoom) / 100f
        // The base size always covers the area, like center-crop. Zoom grows it.
        val scale = max(width / bw, height / bh) * zoom
        val dw = bw * scale
        val dh = bh * scale
        val dx = width * (PictureFit.clampOffset(settings.pictureOffsetX) / 100f)
        val dy = height * (PictureFit.clampOffset(settings.pictureOffsetY) / 100f)
        val angle = PictureFit.clampAngle(settings.pictureAngle).toFloat()

        paint.alpha = (alpha * 255) / 100
        canvas.save()
        canvas.clipRect(left, top, left + width, top + height)
        canvas.translate(left + width / 2f + dx, top + height / 2f + dy)
        canvas.rotate(angle)
        dst.set(-dw / 2f, -dh / 2f, dw / 2f, dh / 2f)
        canvas.drawBitmap(bitmap, null, dst, paint)
        canvas.restore()
        paint.alpha = 255
    }
}
