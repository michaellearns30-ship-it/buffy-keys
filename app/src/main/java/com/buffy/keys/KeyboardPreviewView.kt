package com.buffy.keys

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View
import com.buffy.keys.core.BackgroundMode
import com.buffy.keys.core.KeyHeight
import com.buffy.keys.core.KeyShape
import com.buffy.keys.core.KeyboardSettings
import kotlin.math.max

/**
 * A small live preview for the settings screen. A fake page sits behind the
 * keyboard example, so picture opacity and key opacity are easy to judge.
 */
class KeyboardPreviewView(context: Context) : View(context) {
    private var settings = KeyboardSettings()
    private var picture: Bitmap? = null

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val clip = Path()
    private val dst = RectF()

    fun set(settings: KeyboardSettings, picture: Bitmap?) {
        this.settings = settings
        this.picture = picture
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val radius = dpF(16f)
        clip.reset()
        clip.addRoundRect(0f, 0f, w, h, radius, radius, Path.Direction.CW)
        canvas.save()
        canvas.clipPath(clip)

        // The fake page behind the keyboard.
        fill.style = Paint.Style.FILL
        fill.color = 0xFFEFE9DC.toInt()
        canvas.drawRect(0f, 0f, w, h, fill)
        fill.color = 0xFFD5CEC0.toInt()
        canvas.drawRoundRect(dpF(16f), dpF(14f), w - dpF(16f), dpF(20f), dpF(3f), dpF(3f), fill)
        canvas.drawRoundRect(dpF(16f), dpF(26f), w * 0.62f, dpF(32f), dpF(3f), dpF(3f), fill)
        fill.color = 0xFFE5B45E.toInt()
        canvas.drawRoundRect(w - dpF(92f), dpF(14f), w - dpF(16f), dpF(42f), dpF(8f), dpF(8f), fill)

        val keyH = when (settings.keyHeight) {
            KeyHeight.SHORT -> dpF(30f)
            KeyHeight.NORMAL -> dpF(36f)
            KeyHeight.TALL -> dpF(42f)
        }
        val gap = dpF(4f)
        val toolbarH = dpF(24f)
        val panelH = toolbarH + dpF(8f) + 3f * keyH + 2f * gap
        val panelTop = h - panelH

        val bgPercent = settings.pictureOpacity.coerceIn(0, 100)
        if (settings.backgroundMode == BackgroundMode.PICTURE &&
            picture != null && !picture!!.isRecycled
        ) {
            drawCenterCrop(canvas, picture!!, panelTop, panelH, bgPercent)
        } else if (bgPercent > 0) {
            fill.color = withAlpha(settings.backgroundColor, bgPercent)
            canvas.drawRect(0f, panelTop, w, h, fill)
        }

        // Toolbar label and gear.
        text.textAlign = Paint.Align.LEFT
        text.textSize = dpF(11f)
        text.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        text.color = withAlpha(COLOR_TEXT, 75)
        text.setShadowLayer(dpF(2f), 0f, dpF(1f), 0xB0000000.toInt())
        val labelMetrics = text.fontMetrics
        canvas.drawText(
            "Buffy Keys",
            dpF(12f),
            panelTop + toolbarH / 2f - (labelMetrics.ascent + labelMetrics.descent) / 2f,
            text,
        )
        text.clearShadowLayer()

        val gearCx = w - dpF(22f)
        val gearCy = panelTop + toolbarH / 2f
        fill.color = withAlpha(0xFF11171A.toInt(), settings.keyOpacity)
        canvas.drawRoundRect(
            gearCx - dpF(15f), gearCy - dpF(10f), gearCx + dpF(15f), gearCy + dpF(10f),
            dpF(8f), dpF(8f), fill,
        )
        stroke.color = withAlpha(COLOR_TEXT, 85)
        stroke.strokeWidth = dpF(2f)
        canvas.drawCircle(gearCx, gearCy, dpF(4.2f), stroke)
        fill.color = withAlpha(COLOR_TEXT, 90)
        canvas.drawCircle(gearCx, gearCy, dpF(1.4f), fill)

        val keyRadius = if (settings.keyShape == KeyShape.ROUND) dpF(12f) else dpF(3f)
        val side = dpF(5f)
        val keyGap = dpF(4f)
        val labels = listOf(
            listOf("Q", "W", "E", "R", "T", "Y"),
            listOf("A", "S", "D", "F", "G", "H"),
            listOf("?123", "space", "Enter"),
        )
        val weights = listOf(
            listOf(1f, 1f, 1f, 1f, 1f, 1f),
            listOf(1f, 1f, 1f, 1f, 1f, 1f),
            listOf(1.4f, 3.8f, 1.4f),
        )
        var y = panelTop + toolbarH + dpF(2f)
        for (rowIndex in labels.indices) {
            val row = labels[rowIndex]
            val rowWeights = weights[rowIndex]
            val totalWeight = rowWeights.sum()
            val usable = w - side * 2f - keyGap * (row.size - 1)
            var x = side
            for (index in row.indices) {
                val keyWidth = usable * (rowWeights[index] / totalWeight)
                val rect = RectF(x, y, x + keyWidth, y + keyH)
                val label = row[index]
                val isEnter = label == "Enter"
                val isSpecial = isEnter || label == "?123"
                val baseFill = when {
                    isEnter -> COLOR_AMBER
                    isSpecial -> 0xFF11171A.toInt()
                    else -> 0xFF1C2328.toInt()
                }
                fill.style = Paint.Style.FILL
                fill.color = withAlpha(baseFill, settings.keyOpacity)
                canvas.drawRoundRect(rect, keyRadius, keyRadius, fill)
                if (settings.keyBorder) {
                    stroke.color = withAlpha(
                        0xFF3E4A51.toInt(),
                        (settings.keyOpacity + 25).coerceAtMost(100),
                    )
                    stroke.strokeWidth = dpF(1f)
                    canvas.drawRoundRect(rect, keyRadius, keyRadius, stroke)
                }
                text.textAlign = Paint.Align.CENTER
                text.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                text.textSize = if (label == "space" || isSpecial) keyH * 0.30f else keyH * 0.44f
                text.color = when {
                    isEnter -> COLOR_AMBER_INK
                    label == "space" -> withAlpha(COLOR_TEXT, 65)
                    else -> COLOR_TEXT
                }
                if (!isEnter) text.setShadowLayer(dpF(2f), 0f, dpF(1f), 0xB0000000.toInt())
                val metrics = text.fontMetrics
                canvas.drawText(
                    label,
                    rect.centerX(),
                    rect.centerY() - (metrics.ascent + metrics.descent) / 2f,
                    text,
                )
                text.clearShadowLayer()
                x += keyWidth + keyGap
            }
            y += keyH + gap
        }
        canvas.restore()

        stroke.color = COLOR_LINE
        stroke.strokeWidth = dpF(1f)
        canvas.drawRoundRect(
            dpF(0.5f), dpF(0.5f), w - dpF(0.5f), h - dpF(0.5f),
            radius, radius, stroke,
        )
    }

    private fun drawCenterCrop(canvas: Canvas, bitmap: Bitmap, top: Float, height: Float, alphaPercent: Int) {
        if (alphaPercent <= 0) return
        val vw = width.toFloat()
        val bw = bitmap.width.toFloat()
        val bh = bitmap.height.toFloat()
        if (bw <= 0f || bh <= 0f) return
        val scale = max(vw / bw, height / bh)
        val dw = bw * scale
        val dh = bh * scale
        val left = (vw - dw) / 2f
        val drawTop = top + (height - dh) / 2f
        dst.set(left, drawTop, left + dw, drawTop + dh)
        bitmapPaint.alpha = (alphaPercent * 255) / 100
        canvas.save()
        canvas.clipRect(0f, top, vw, top + height)
        canvas.drawBitmap(bitmap, null, dst, bitmapPaint)
        canvas.restore()
        bitmapPaint.alpha = 255
    }
}
