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
import com.buffy.keys.core.KeyRole
import com.buffy.keys.core.KeySpec
import com.buffy.keys.core.KeyboardLayout
import com.buffy.keys.core.KeyboardPage
import com.buffy.keys.core.KeyboardSettings
import com.buffy.keys.core.PreviewGeometry
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * A small live preview for the settings screen and the picture fit editor.
 * A fake page sits behind the keyboard example, so picture opacity, key
 * opacity, key height, key shape and the picture fit are easy to judge.
 * The keyboard panel keeps the real keyboard's proportions and detail.
 */
class KeyboardPreviewView(context: Context) : View(context) {
    private var settings = KeyboardSettings()
    private var picture: Bitmap? = null

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val clip = Path()
    private val rect = RectF()
    private val panel = RectF()

    fun set(settings: KeyboardSettings, picture: Bitmap?) {
        val heightChanged = settings.keyHeightDp != this.settings.keyHeightDp ||
            settings.showNumberRow != this.settings.showNumberRow
        this.settings = settings
        this.picture = picture
        if (heightChanged) requestLayout()
        invalidate()
    }

    /** The view grows and shrinks with the keyboard height, always at full preview width. */
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val density = resources.displayMetrics.density
        val width = if (MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED) {
            dp(360)
        } else {
            MeasureSpec.getSize(widthMeasureSpec)
        }
        val desiredHeight = PreviewGeometry.totalHeightPx(
            width.toFloat(),
            density,
            settings.keyHeightDp,
            settings.showNumberRow,
        ).roundToInt()
        setMeasuredDimension(width, resolveSize(desiredHeight, heightMeasureSpec))
    }

    /** Where the keyboard sits inside this view. The fit editor uses it for drag. */
    fun panelRect(): RectF {
        computePanel(width.toFloat(), height.toFloat())
        return RectF(panel)
    }

    private fun computePanel(w: Float, h: Float) {
        if (w <= 0f || h <= 0f) {
            panel.set(0f, 0f, 0f, 0f)
            return
        }
        val panelH = PreviewGeometry.panelHeightPx(
            w,
            resources.displayMetrics.density,
            settings.keyHeightDp,
            settings.showNumberRow,
        )
        // Full width, like the real keyboard spans the phone. The mock page shows only above it.
        panel.set(0f, h - panelH, w, h)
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
        canvas.drawRoundRect(dpF(16f), dpF(12f), w - dpF(16f), dpF(18f), dpF(3f), dpF(3f), fill)
        canvas.drawRoundRect(dpF(16f), dpF(24f), w * 0.62f, dpF(30f), dpF(3f), dpF(3f), fill)
        fill.color = 0xFFE5B45E.toInt()
        canvas.drawRoundRect(w - dpF(92f), dpF(12f), w - dpF(16f), dpF(40f), dpF(8f), dpF(8f), fill)

        computePanel(w, h)
        val panelW = panel.width()
        val panelH = panel.height()
        val scale = PreviewGeometry.scale(w, resources.displayMetrics.density)
        if (panelW <= 0f || panelH <= 0f) {
            canvas.restore()
            return
        }

        // The keyboard background: the picture with its saved fit, or solid colour.
        val bgPercent = settings.pictureOpacity.coerceIn(0, 100)
        val bmp = picture
        if (settings.backgroundMode == BackgroundMode.PICTURE &&
            bmp != null && !bmp.isRecycled
        ) {
            PictureLayer.draw(canvas, bmp, panel.left, panel.top, panelW, panelH, settings, bgPercent)
        } else if (bgPercent > 0) {
            fill.color = withAlpha(settings.backgroundColor, bgPercent)
            canvas.drawRect(panel.left, panel.top, panel.right, panel.bottom, fill)
        }

        val side = dpF(5f) * scale
        val keyGap = dpF(5f) * scale
        val rowGap = dpF(5f) * scale
        val topPad = dpF(4f) * scale
        val toolbarH = dpF(38f) * scale
        val keyH = dpF(settings.keyHeightDp.toFloat()) * scale
        val keyRadius = dpF(settings.keyShape.cornerRadiusDp) * scale
        val keyPercent = settings.keyOpacity.coerceIn(0, 100)

        // Toolbar label and gear.
        text.textAlign = Paint.Align.LEFT
        text.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        text.textSize = dpF(13f) * scale
        text.color = withAlpha(0xFFFFFFFF.toInt(), 72)
        text.setShadowLayer(dpF(2f) * scale, 0f, dpF(1f) * scale, 0xA0000000.toInt())
        val labelMetrics = text.fontMetrics
        canvas.drawText(
            "Buffy Keys",
            panel.left + side + dpF(8f) * scale,
            panel.top + toolbarH / 2f - (labelMetrics.ascent + labelMetrics.descent) / 2f,
            text,
        )
        text.clearShadowLayer()

        val gearW = dpF(42f) * scale
        val gearPad = dpF(3f) * scale
        rect.set(
            panel.right - side - gearW,
            panel.top + gearPad,
            panel.right - side,
            panel.top + toolbarH - gearPad,
        )
        fill.style = Paint.Style.FILL
        fill.color = withAlpha(0xFF11171A.toInt(), keyPercent)
        canvas.drawRoundRect(rect, keyRadius, keyRadius, fill)
        if (settings.keyBorder) {
            stroke.color = withAlpha(0xFF3E4A51.toInt(), (keyPercent + 25).coerceAtMost(100))
            stroke.strokeWidth = dpF(1f) * scale
            canvas.drawRoundRect(rect, keyRadius, keyRadius, stroke)
        }
        val gearCx = rect.centerX()
        val gearCy = rect.centerY()
        val u = dpF(1f) * scale
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = 1.8f * u
        stroke.color = 0xFFF0F4F4.toInt()
        canvas.drawCircle(gearCx, gearCy, 4.2f * u, stroke)
        stroke.strokeWidth = 2.0f * u
        for (index in 0 until 8) {
            val angle = Math.toRadians((index * 45).toDouble())
            val cosine = kotlin.math.cos(angle).toFloat()
            val sine = kotlin.math.sin(angle).toFloat()
            canvas.drawLine(
                gearCx + cosine * 5.9f * u,
                gearCy + sine * 5.9f * u,
                gearCx + cosine * 7.8f * u,
                gearCy + sine * 7.8f * u,
                stroke,
            )
        }
        fill.style = Paint.Style.FILL
        fill.color = 0xFFF0F4F4.toInt()
        canvas.drawCircle(gearCx, gearCy, 1.3f * u, fill)

        // Keys, using the same rows, weights, colours and shapes as the real keyboard.
        val rows = KeyboardLayout.rowsFor(KeyboardPage.LETTERS, settings.showNumberRow)
        var y = panel.top + toolbarH + topPad
        for (row in rows) {
            var x = panel.left + side
            val totalWeight = row.sumOf { it.weight.toDouble() }.toFloat()
            val usable = panelW - side * 2f - keyGap * (row.size - 1)
            for (key in row) {
                val keyWidth = usable * (key.weight / totalWeight)
                rect.set(x, y, x + keyWidth, y + keyH)
                drawKey(canvas, key, rect, keyPercent, keyRadius, keyH)
                x += keyWidth + keyGap
            }
            y += keyH + rowGap
        }
        canvas.restore()

        stroke.style = Paint.Style.STROKE
        stroke.color = COLOR_LINE
        stroke.strokeWidth = dpF(1f)
        canvas.drawRoundRect(
            dpF(0.5f), dpF(0.5f), w - dpF(0.5f), h - dpF(0.5f),
            radius, radius, stroke,
        )
    }

    private fun drawKey(
        canvas: Canvas,
        key: KeySpec,
        r: RectF,
        keyPercent: Int,
        keyRadius: Float,
        keyH: Float,
    ) {
        val scale = keyH / dpF(settings.keyHeightDp.toFloat().coerceAtLeast(1f))
        val isEnter = key.role == KeyRole.ENTER
        val isSpecial = key.role == KeyRole.SHIFT ||
            key.role == KeyRole.BACKSPACE ||
            key.role == KeyRole.SYMBOLS
        val baseFill = when {
            isEnter -> 0xFFF5C26B.toInt()
            isSpecial -> 0xFF11171A.toInt()
            else -> 0xFF1C2328.toInt()
        }
        val ink = if (isEnter) 0xFF201703.toInt() else 0xFFF0F4F4.toInt()

        fill.style = Paint.Style.FILL
        fill.color = withAlpha(baseFill, keyPercent)
        if (keyRadius > 0f) {
            canvas.drawRoundRect(r, keyRadius, keyRadius, fill)
        } else {
            // Square keys: straight edges, sharp corners.
            canvas.drawRect(r, fill)
        }
        if (settings.keyBorder) {
            stroke.style = Paint.Style.STROKE
            stroke.color = withAlpha(0xFF3E4A51.toInt(), (keyPercent + 25).coerceAtMost(100))
            stroke.strokeWidth = dpF(1f) * scale
            if (keyRadius > 0f) {
                canvas.drawRoundRect(r, keyRadius, keyRadius, stroke)
            } else {
                val inset = stroke.strokeWidth / 2f
                canvas.drawRect(r.left + inset, r.top + inset, r.right - inset, r.bottom - inset, stroke)
            }
        }

        val label = when (key.role) {
            KeyRole.LETTER -> key.code.uppercase()
            KeyRole.SHIFT -> "⇧"
            KeyRole.BACKSPACE -> "⌫"
            KeyRole.ENTER -> "↵"
            KeyRole.SYMBOLS -> key.label
            KeyRole.SPACE -> "space"
            else -> key.code
        }
        val sizeFraction = when (key.role) {
            KeyRole.LETTER -> 0.46f
            KeyRole.SPACE -> 0.30f
            KeyRole.SYMBOLS -> 0.33f
            KeyRole.SHIFT, KeyRole.BACKSPACE, KeyRole.ENTER -> 0.42f
            else -> 0.42f
        }
        text.textAlign = Paint.Align.CENTER
        text.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        text.textSize = min(keyH * sizeFraction, dpF(26f) * scale)
        text.color = if (key.role == KeyRole.SPACE) withAlpha(ink, 65) else ink
        if (!isEnter) {
            text.setShadowLayer(dpF(2.5f) * scale, 0f, dpF(1f) * scale, 0xB0000000.toInt())
        } else {
            text.clearShadowLayer()
        }
        val metrics = text.fontMetrics
        canvas.drawText(label, r.centerX(), r.centerY() - (metrics.ascent + metrics.descent) / 2f, text)
        text.clearShadowLayer()
    }
}
