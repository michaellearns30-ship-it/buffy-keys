package com.buffy.keys

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import com.buffy.keys.core.BackgroundMode
import com.buffy.keys.core.KeyRole
import com.buffy.keys.core.KeySpec
import com.buffy.keys.core.KeyboardLayout
import com.buffy.keys.core.KeyboardPage
import com.buffy.keys.core.KeyboardSettings
import com.buffy.keys.core.ShiftLogic
import com.buffy.keys.core.ShiftState
import com.buffy.keys.core.SwipePoint
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Draws the whole keyboard with Canvas and handles touches itself.
 * This keeps long-press symbols, hold-to-repeat Backspace, double-tap Shift,
 * key shapes and see-through backgrounds under one roof.
 */
class KeyboardView(context: Context) : View(context) {
    interface Listener {
        fun onText(text: String, role: KeyRole)
        fun onBackspaceDown()
        fun onBackspaceUp()
        fun onShift()
        fun onTogglePage()
        fun onEnter()
        fun onOpenSettings()
        fun onLongPressHaptic()

        /** The microphone button in the toolbar was tapped. */
        fun onVoice()

        /**
         * Called when a finger slides across letter keys and lifts. [path] is the
         * finger path in view pixels, [keys] the centre of every letter key, and
         * [start] and [end] the letters where the finger touched down and lifted.
         */
        fun onSwipe(
            path: List<SwipePoint>,
            keys: Map<Char, SwipePoint>,
            keyHeightPx: Float,
            start: Char,
            end: Char,
        )
    }

    private data class Hit(val key: KeySpec, val rect: RectF)

    var listener: Listener? = null

    var shiftState: ShiftState = ShiftState.OFF
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    var page: KeyboardPage = KeyboardPage.LETTERS
        set(value) {
            if (field != value) {
                field = value
                layoutDirty = true
                invalidate()
            }
        }

    var bottomInsetPx: Int = 0
        set(value) {
            if (field != value) {
                field = value
                requestLayout()
                invalidate()
            }
        }

    /** True while the phone's speech service is listening. The mic button lights up. */
    var listening: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    /** Short plain message shown on the toolbar in place of the app name. Null hides it. */
    var statusMessage: String? = null
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    private var settings = KeyboardSettings()
    private var background: Bitmap? = null
    private val hits = ArrayList<Hit>()
    private val gearRect = RectF()
    private val micRect = RectF()
    private var layoutDirty = true

    private var pressed: Hit? = null
    private var pressedPointerId = -1
    private var longPressActive = false
    private var activeAlt: String? = null
    private var swiping = false
    private var swipePointerId = -1
    private var swipeStartLetter: Char? = null
    private val swipePath = ArrayList<SwipePoint>()
    // Bitmap of the keys, drawn once when a swipe begins and reused for every move event.
    private var swipeLayer: Bitmap? = null
    private val handler = Handler(Looper.getMainLooper())
    private val longPressRunnable = Runnable {
        val hit = pressed ?: return@Runnable
        if (hit.key.role == KeyRole.GEAR || hit.key.role == KeyRole.BACKSPACE) return@Runnable
        val alt = hit.key.alt ?: return@Runnable
        longPressActive = true
        activeAlt = alt
        listener?.onLongPressHaptic()
        invalidate()
    }

    /* ------------------------------------------------------------- geometry */

    private val toolbarHeight = dpF(38f)
    private val topPad = dpF(4f)
    private val rowGap = dpF(5f)
    private val bottomPad = dpF(6f)
    private val sidePad = dpF(5f)
    private val keyGap = dpF(5f)

    fun applyLook(newSettings: KeyboardSettings, newBackground: Bitmap?) {
        val heightMayChange = newSettings.keyHeightDp != settings.keyHeightDp ||
            newSettings.showNumberRow != settings.showNumberRow
        settings = newSettings
        background = newBackground
        layoutDirty = true
        if (heightMayChange) requestLayout()
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val rowCount = KeyboardLayout.rowsFor(page, settings.showNumberRow).size
        val keyH = dpF(settings.keyHeightDp.toFloat())
        val desiredHeight = toolbarHeight + topPad + rowCount * keyH +
            max(0, rowCount - 1) * rowGap + bottomPad + bottomInsetPx
        setMeasuredDimension(
            resolveSize(max(width, dp(320)), widthMeasureSpec),
            resolveSize(desiredHeight.toInt(), heightMeasureSpec),
        )
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        layoutDirty = true
    }

    private fun ensureLayout() {
        if (!layoutDirty) return
        layoutDirty = false
        hits.clear()
        val w = width.toFloat()
        if (w <= 0f) return
        val rows = KeyboardLayout.rowsFor(page, settings.showNumberRow)
        val keyH = dpF(settings.keyHeightDp.toFloat())
        var y = toolbarHeight + topPad
        for (row in rows) {
            val totalWeight = row.sumOf { it.weight.toDouble() }.toFloat()
            val usable = w - sidePad * 2f - keyGap * (row.size - 1)
            var x = sidePad
            for (key in row) {
                val keyWidth = usable * (key.weight / totalWeight)
                hits.add(Hit(key, RectF(x, y, x + keyWidth, y + keyH)))
                x += keyWidth + keyGap
            }
            y += keyH + rowGap
        }
        gearRect.set(w - sidePad - dpF(42f), dpF(3f), w - sidePad, toolbarHeight - dpF(3f))
        micRect.set(gearRect.left - dpF(5f) - dpF(42f), dpF(3f), gearRect.left - dpF(5f), toolbarHeight - dpF(3f))
    }

    private fun hitAt(x: Float, y: Float): Hit? {
        ensureLayout()
        if (gearRect.contains(x, y)) return Hit(KeyboardLayout.GEAR_KEY, RectF(gearRect))
        if (micRect.contains(x, y)) return Hit(KeyboardLayout.MIC_KEY, RectF(micRect))
        for (hit in hits) {
            if (hit.rect.contains(x, y)) return hit
        }
        // Small gaps between keys snap to the nearest key in the same row.
        var best: Hit? = null
        var bestDistance = Float.MAX_VALUE
        for (hit in hits) {
            if (y >= hit.rect.top - rowGap / 2f && y <= hit.rect.bottom + rowGap / 2f) {
                val dx = when {
                    x < hit.rect.left -> hit.rect.left - x
                    x > hit.rect.right -> x - hit.rect.right
                    else -> 0f
                }
                if (dx <= keyGap && dx < bestDistance) {
                    bestDistance = dx
                    best = hit
                }
            }
        }
        return best
    }

    /* ---------------------------------------------------------------- touch */

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                cancelPressInternal(stopBackspace = true)
                val hit = hitAt(event.x, event.y) ?: return true
                pressed = hit
                pressedPointerId = event.getPointerId(0)
                longPressActive = false
                activeAlt = null
                swiping = false
                swipePointerId = -1
                swipePath.clear()
                // Only a letter key on the letters page can begin a swipe word.
                swipeStartLetter = if (hit.key.role == KeyRole.LETTER && page == KeyboardPage.LETTERS) {
                    hit.key.code.firstOrNull()
                } else {
                    null
                }
                if (hit.key.role == KeyRole.BACKSPACE) {
                    listener?.onBackspaceDown()
                } else if (hit.key.alt != null && hit.key.role != KeyRole.GEAR) {
                    handler.postDelayed(longPressRunnable, LONG_PRESS_MS)
                }
                invalidate()
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (swiping) {
                    val index = event.findPointerIndex(swipePointerId)
                    if (index >= 0) {
                        if (addSwipePoint(event.getX(index), event.getY(index))) invalidate()
                    }
                    return true
                }
                val hit = pressed ?: return true
                val index = event.findPointerIndex(pressedPointerId)
                if (index < 0) return true
                val x = event.getX(index)
                val y = event.getY(index)
                val inside = when (hit.key.role) {
                    KeyRole.GEAR -> gearRect.contains(x, y)
                    KeyRole.MIC -> micRect.contains(x, y)
                    else -> hit.rect.contains(x, y)
                }
                if (!inside) {
                    // Sliding off a letter key starts a swipe; sliding off any other key cancels, as before.
                    val canSwipe = swipeStartLetter != null && page == KeyboardPage.LETTERS
                    if (canSwipe) startSwipe(hit, event.getPointerId(index), x, y)
                    cancelPressInternal(stopBackspace = true)
                    // Freeze the keys in a bitmap now, so each move event only draws the trail.
                    if (canSwipe) buildSwipeLayer()
                    invalidate()
                }
                return true
            }

            MotionEvent.ACTION_UP -> {
                if (swiping) {
                    val index = event.findPointerIndex(swipePointerId)
                    if (index >= 0) finishSwipe(event.getX(index), event.getY(index))
                    endSwipe()
                    invalidate()
                    return true
                }
                val hit = pressed
                val key = hit?.key
                val alt = activeAlt
                val wasLongPress = longPressActive
                pressed = null
                pressedPointerId = -1
                longPressActive = false
                activeAlt = null
                handler.removeCallbacks(longPressRunnable)
                if (key != null) {
                    if (key.role == KeyRole.BACKSPACE) {
                        listener?.onBackspaceUp()
                    } else if (wasLongPress && alt != null) {
                        listener?.onText(alt, KeyRole.SYMBOL)
                    } else {
                        when (key.role) {
                            KeyRole.SHIFT -> listener?.onShift()
                            KeyRole.SYMBOLS -> listener?.onTogglePage()
                            KeyRole.ENTER -> listener?.onEnter()
                            KeyRole.GEAR -> listener?.onOpenSettings()
                            KeyRole.MIC -> listener?.onVoice()
                            KeyRole.LETTER -> listener?.onText(
                                ShiftLogic.letterOutput(key.code, shiftState),
                                KeyRole.LETTER,
                            )
                            KeyRole.BACKSPACE -> {}
                            else -> listener?.onText(key.code, key.role)
                        }
                    }
                }
                invalidate()
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                endSwipe()
                cancelPressInternal(stopBackspace = true)
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun cancelPressInternal(stopBackspace: Boolean) {
        handler.removeCallbacks(longPressRunnable)
        val hit = pressed
        pressed = null
        pressedPointerId = -1
        longPressActive = false
        activeAlt = null
        if (stopBackspace && hit?.key?.role == KeyRole.BACKSPACE) listener?.onBackspaceUp()
    }

    /** Stops any press, repeat or swipe when the keyboard goes away. */
    fun cancelPresses() {
        endSwipe()
        cancelPressInternal(stopBackspace = true)
        invalidate()
    }

    /* ----------------------------------------------------------------- swipe */

    private fun startSwipe(hit: Hit, pointerId: Int, x: Float, y: Float) {
        swiping = true
        swipePointerId = pointerId
        swipePath.clear()
        swipePath.add(SwipePoint(hit.rect.centerX(), hit.rect.centerY()))
        addSwipePoint(x, y)
    }

    private fun addSwipePoint(x: Float, y: Float): Boolean {
        val gap = dpF(settings.keyHeightDp.toFloat()) * 0.08f
        val last = swipePath.lastOrNull()
        if (last != null) {
            val dx = x - last.x
            val dy = y - last.y
            if (dx * dx + dy * dy < gap * gap) return false
        }
        swipePath.add(SwipePoint(x, y))
        return true
    }

    private fun buildSwipeLayer() {
        recycleSwipeLayer()
        if (width <= 0 || height <= 0) return
        val layer = runCatching {
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        }.getOrNull() ?: return
        drawKeyboard(Canvas(layer))
        swipeLayer = layer
    }

    private fun recycleSwipeLayer() {
        swipeLayer?.recycle()
        swipeLayer = null
    }

    private fun endSwipe() {
        swiping = false
        swipePointerId = -1
        swipeStartLetter = null
        swipePath.clear()
        recycleSwipeLayer()
    }

    private fun finishSwipe(x: Float, y: Float) {
        val start = swipeStartLetter ?: return
        if (page != KeyboardPage.LETTERS) return
        ensureLayout()
        val last = swipePath.lastOrNull()
        if (last == null || last.x != x || last.y != y) swipePath.add(SwipePoint(x, y))
        val letterHits = hits.filter { it.key.role == KeyRole.LETTER }
        if (letterHits.isEmpty()) return

        // Lifting on a control key (space, backspace, enter, and so on) is not a swipe word.
        val endHit = hitAt(x, y)
        val endLetter: Char = when {
            endHit != null && endHit.key.role == KeyRole.LETTER -> endHit.key.code.first()
            endHit != null -> return
            else -> {
                // Lifted in a small gap: use the nearest letter key if the finger is still on the keys.
                val top = letterHits.minOf { it.rect.top }
                val bottom = letterHits.maxOf { it.rect.bottom }
                if (y < top - rowGap || y > bottom + rowGap) return
                val nearest = letterHits.minByOrNull { squaredDistanceToRect(x, y, it.rect) } ?: return
                nearest.key.code.first()
            }
        }

        // A swipe word needs at least two different letter keys under the finger.
        val visited = HashSet<Char>()
        visited.add(start)
        visited.add(endLetter)
        for (index in swipePath.indices) {
            val point = swipePath[index]
            for (h in letterHits) {
                val insidePoint = h.rect.contains(point.x, point.y)
                val insideMid = index > 0 && squaredDistanceToRect(
                    (swipePath[index - 1].x + point.x) / 2f,
                    (swipePath[index - 1].y + point.y) / 2f,
                    h.rect,
                ) == 0f
                if (insidePoint || insideMid) visited.add(h.key.code.first())
            }
        }
        if (visited.size < 2) return

        val centres = HashMap<Char, SwipePoint>()
        for (h in letterHits) centres[h.key.code.first()] = SwipePoint(h.rect.centerX(), h.rect.centerY())
        listener?.onSwipe(swipePath.toList(), centres, dpF(settings.keyHeightDp.toFloat()), start, endLetter)
    }

    private fun squaredDistanceToRect(x: Float, y: Float, rect: RectF): Float {
        val dx = when {
            x < rect.left -> rect.left - x
            x > rect.right -> x - rect.right
            else -> 0f
        }
        val dy = when {
            y < rect.top -> rect.top - y
            y > rect.bottom -> y - rect.bottom
            else -> 0f
        }
        return dx * dx + dy * dy
    }

    /* --------------------------------------------------------------- drawing */

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
    }
    private val path = Path()
    private val popupRect = RectF()
    private val arcRect = RectF()
    private val trailPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    // Made once. Creating a Typeface for every key on every redraw was wasted work.
    private val regularTypeface = Typeface.create("sans-serif", Typeface.NORMAL)
    private val mediumTypeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        ensureLayout()
        // While a swipe is in progress the keys do not change, so draw the cached
        // key layer and then only the amber trail. Much less work per move event.
        val layer = swipeLayer
        if (swiping && layer != null && !layer.isRecycled) {
            canvas.drawBitmap(layer, 0f, 0f, null)
        } else {
            drawKeyboard(canvas)
        }

        drawSwipeTrail(canvas)

        val hit = pressed
        val alt = activeAlt
        if (longPressActive && hit != null && alt != null) drawPopup(canvas, hit, alt)
    }

    /** Background, keys and toolbar. Everything except the swipe trail and the long-press popup. */
    private fun drawKeyboard(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()

        // Background layer: picture or solid colour, at picture opacity.
        val bgPercent = settings.pictureOpacity.coerceIn(0, 100)
        val bitmap = background
        if (settings.backgroundMode == BackgroundMode.PICTURE &&
            bitmap != null && !bitmap.isRecycled
        ) {
            PictureLayer.draw(canvas, bitmap, 0f, 0f, w, h, settings, bgPercent)
        } else if (bgPercent > 0) {
            fillPaint.style = Paint.Style.FILL
            fillPaint.color = withAlpha(settings.backgroundColor, bgPercent)
            canvas.drawRect(0f, 0f, w, h, fillPaint)
        }

        for (hit in hits) drawKey(canvas, hit)
        drawGear(canvas)
        drawMic(canvas)
        drawToolbarLabel(canvas)
    }

    /** Amber line that follows the finger while a swipe word is being drawn. */
    private fun drawSwipeTrail(canvas: Canvas) {
        if (!swiping || swipePath.size < 2) return
        trailPaint.style = Paint.Style.STROKE
        trailPaint.strokeCap = Paint.Cap.ROUND
        trailPaint.strokeJoin = Paint.Join.ROUND
        trailPaint.strokeWidth = dpF(3f)
        trailPaint.color = withAlpha(AMBER, 190)
        path.reset()
        path.moveTo(swipePath[0].x, swipePath[0].y)
        for (index in 1 until swipePath.size) path.lineTo(swipePath[index].x, swipePath[index].y)
        canvas.drawPath(path, trailPaint)
        trailPaint.style = Paint.Style.FILL
        canvas.drawCircle(swipePath.last().x, swipePath.last().y, dpF(5f), trailPaint)
    }

    /** Round keys have soft corners. Square keys have a radius of 0, so edges are straight. */
    private fun keyCornerRadius(): Float = dpF(settings.keyShape.cornerRadiusDp)

    private fun drawKey(canvas: Canvas, hit: Hit) {
        val key = hit.key
        val rect = hit.rect
        val keyPercent = settings.keyOpacity.coerceIn(0, 100)
        val radius = keyCornerRadius()
        val baseFill = when (key.role) {
            KeyRole.ENTER -> AMBER
            KeyRole.SHIFT, KeyRole.BACKSPACE, KeyRole.SYMBOLS -> SPECIAL_FILL
            else -> KEY_FILL
        }
        val ink = if (key.role == KeyRole.ENTER) AMBER_INK else KEY_TEXT

        fillPaint.style = Paint.Style.FILL
        fillPaint.color = withAlpha(baseFill, keyPercent)
        canvas.drawRoundRect(rect, radius, radius, fillPaint)

        if (pressed == hit) {
            val overlay = if (key.role == KeyRole.ENTER) 0xFFFFFFFF.toInt() else AMBER
            fillPaint.color = withAlpha(overlay, 38)
            canvas.drawRoundRect(rect, radius, radius, fillPaint)
        }
        if (settings.keyBorder) {
            strokePaint.color = withAlpha(BORDER, (keyPercent + 25).coerceAtMost(100))
            strokePaint.strokeWidth = dpF(1f)
            canvas.drawRoundRect(
                rect.left + dpF(0.5f),
                rect.top + dpF(0.5f),
                rect.right - dpF(0.5f),
                rect.bottom - dpF(0.5f),
                radius,
                radius,
                strokePaint,
            )
        }

        val cx = rect.centerX()
        val cy = rect.centerY()
        when (key.role) {
            KeyRole.SHIFT -> drawShiftIcon(canvas, cx, cy, ink)
            KeyRole.BACKSPACE -> drawBackspaceIcon(canvas, cx, cy, ink)
            KeyRole.ENTER -> drawEnterIcon(canvas, cx, cy, ink)
            KeyRole.SPACE -> drawCenteredText(
                canvas, key.label, cx, cy, rect.height() * 0.30f, withAlpha(ink, 65), medium = true,
            )
            KeyRole.SYMBOLS -> drawCenteredText(
                canvas, key.label, cx, cy, rect.height() * 0.33f, ink, medium = true,
            )
            KeyRole.LETTER -> drawCenteredText(
                canvas,
                ShiftLogic.letterOutput(key.code, shiftState),
                cx,
                cy,
                rect.height() * 0.46f,
                ink,
                medium = true,
            )
            KeyRole.CHARACTER -> drawCenteredText(
                canvas, key.code, cx, cy, rect.height() * 0.44f, ink, medium = true,
            )
            KeyRole.NUMBER, KeyRole.SYMBOL -> drawCenteredText(
                canvas, key.code, cx, cy, rect.height() * 0.42f, ink, medium = true,
            )
            KeyRole.GEAR, KeyRole.MIC -> {}
        }
    }

    private fun drawCenteredText(
        canvas: Canvas,
        textValue: String,
        cx: Float,
        cy: Float,
        sizePx: Float,
        color: Int,
        medium: Boolean,
    ) {
        if (textValue.isEmpty()) return
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = min(sizePx, dpF(26f))
        textPaint.color = color
        textPaint.typeface = if (medium) mediumTypeface else regularTypeface
        textPaint.setShadowLayer(dpF(2.5f), 0f, dpF(1f), 0xB0000000.toInt())
        val metrics = textPaint.fontMetrics
        val baseline = cy - (metrics.ascent + metrics.descent) / 2f
        canvas.drawText(textValue, cx, baseline, textPaint)
        textPaint.clearShadowLayer()
    }

    private fun drawShiftIcon(canvas: Canvas, cx: Float, cy: Float, ink: Int) {
        val u = dpF(1f)
        val active = shiftState != ShiftState.OFF
        iconPaint.color = if (active) AMBER else ink
        iconPaint.strokeWidth = 2f * u
        iconPaint.style = if (active) Paint.Style.FILL else Paint.Style.STROKE
        path.reset()
        path.moveTo(cx, cy - 9f * u)
        path.lineTo(cx - 9.5f * u, cy + 1f * u)
        path.lineTo(cx - 3.8f * u, cy + 1f * u)
        path.lineTo(cx - 3.8f * u, cy + 8.5f * u)
        path.lineTo(cx + 3.8f * u, cy + 8.5f * u)
        path.lineTo(cx + 3.8f * u, cy + 1f * u)
        path.lineTo(cx + 9.5f * u, cy + 1f * u)
        path.close()
        canvas.drawPath(path, iconPaint)
        if (shiftState == ShiftState.CAPS) {
            iconPaint.style = Paint.Style.FILL
            iconPaint.color = AMBER
            canvas.drawCircle(cx, cy + 12.3f * u, 1.7f * u, iconPaint)
        }
    }

    private fun drawBackspaceIcon(canvas: Canvas, cx: Float, cy: Float, ink: Int) {
        val u = dpF(1f)
        iconPaint.style = Paint.Style.STROKE
        iconPaint.strokeWidth = 2f * u
        iconPaint.color = ink
        path.reset()
        path.moveTo(cx - 10.5f * u, cy)
        path.lineTo(cx - 4.6f * u, cy - 8f * u)
        path.lineTo(cx + 10.5f * u, cy - 8f * u)
        path.lineTo(cx + 10.5f * u, cy + 8f * u)
        path.lineTo(cx - 4.6f * u, cy + 8f * u)
        path.close()
        canvas.drawPath(path, iconPaint)
        canvas.drawLine(cx - 1.5f * u, cy - 3f * u, cx + 4.8f * u, cy + 3f * u, iconPaint)
        canvas.drawLine(cx + 4.8f * u, cy - 3f * u, cx - 1.5f * u, cy + 3f * u, iconPaint)
    }

    private fun drawEnterIcon(canvas: Canvas, cx: Float, cy: Float, ink: Int) {
        val u = dpF(1f)
        iconPaint.style = Paint.Style.STROKE
        iconPaint.strokeWidth = 2.2f * u
        iconPaint.color = ink
        path.reset()
        path.moveTo(cx + 9.5f * u, cy - 8.5f * u)
        path.lineTo(cx + 9.5f * u, cy + 2f * u)
        path.lineTo(cx - 8.5f * u, cy + 2f * u)
        canvas.drawPath(path, iconPaint)
        path.reset()
        path.moveTo(cx - 2.8f * u, cy - 3.8f * u)
        path.lineTo(cx - 9.5f * u, cy + 2f * u)
        path.lineTo(cx - 2.8f * u, cy + 7.8f * u)
        canvas.drawPath(path, iconPaint)
    }

    private fun drawGear(canvas: Canvas) {
        val keyPercent = settings.keyOpacity.coerceIn(0, 100)
        val radius = keyCornerRadius()
        fillPaint.style = Paint.Style.FILL
        fillPaint.color = withAlpha(SPECIAL_FILL, keyPercent)
        canvas.drawRoundRect(gearRect, radius, radius, fillPaint)
        if (pressed?.key?.role == KeyRole.GEAR) {
            fillPaint.color = withAlpha(AMBER, 38)
            canvas.drawRoundRect(gearRect, radius, radius, fillPaint)
        }
        if (settings.keyBorder) {
            strokePaint.color = withAlpha(BORDER, (keyPercent + 25).coerceAtMost(100))
            strokePaint.strokeWidth = dpF(1f)
            canvas.drawRoundRect(gearRect, radius, radius, strokePaint)
        }

        val cx = gearRect.centerX()
        val cy = gearRect.centerY()
        val u = dpF(1f)
        iconPaint.style = Paint.Style.STROKE
        iconPaint.strokeWidth = 2.1f * u
        iconPaint.color = KEY_TEXT
        canvas.drawCircle(cx, cy, 5.6f * u, iconPaint)
        iconPaint.strokeWidth = 2.4f * u
        for (index in 0 until 8) {
            val angle = Math.toRadians((index * 45).toDouble())
            val cosine = cos(angle).toFloat()
            val sine = sin(angle).toFloat()
            canvas.drawLine(
                cx + cosine * 7.8f * u,
                cy + sine * 7.8f * u,
                cx + cosine * 10.6f * u,
                cy + sine * 10.6f * u,
                iconPaint,
            )
        }
        iconPaint.style = Paint.Style.FILL
        canvas.drawCircle(cx, cy, 1.7f * u, iconPaint)
    }

    private fun drawMic(canvas: Canvas) {
        val keyPercent = settings.keyOpacity.coerceIn(0, 100)
        val radius = keyCornerRadius()
        fillPaint.style = Paint.Style.FILL
        fillPaint.color = withAlpha(SPECIAL_FILL, keyPercent)
        canvas.drawRoundRect(micRect, radius, radius, fillPaint)
        if (listening) {
            fillPaint.color = withAlpha(AMBER, 72)
            canvas.drawRoundRect(micRect, radius, radius, fillPaint)
        } else if (pressed?.key?.role == KeyRole.MIC) {
            fillPaint.color = withAlpha(AMBER, 38)
            canvas.drawRoundRect(micRect, radius, radius, fillPaint)
        }
        if (settings.keyBorder) {
            strokePaint.color = withAlpha(BORDER, (keyPercent + 25).coerceAtMost(100))
            strokePaint.strokeWidth = dpF(1f)
            canvas.drawRoundRect(
                micRect.left + dpF(0.5f),
                micRect.top + dpF(0.5f),
                micRect.right - dpF(0.5f),
                micRect.bottom - dpF(0.5f),
                radius,
                radius,
                strokePaint,
            )
        }

        val cx = micRect.centerX()
        val cy = micRect.centerY()
        val u = dpF(1f)
        val ink = if (listening) AMBER_INK else KEY_TEXT
        iconPaint.style = Paint.Style.STROKE
        iconPaint.strokeWidth = 2f * u
        iconPaint.color = ink
        // Capsule of the microphone.
        canvas.drawRoundRect(
            cx - 3.4f * u,
            cy - 9.4f * u,
            cx + 3.4f * u,
            cy + 2.2f * u,
            3.4f * u,
            3.4f * u,
            iconPaint,
        )
        // Cradle under the capsule, then the stand.
        arcRect.set(cx - 7.4f * u, cy - 4.6f * u, cx + 7.4f * u, cy + 6.4f * u)
        canvas.drawArc(arcRect, 0f, 180f, false, iconPaint)
        canvas.drawLine(cx, cy + 6.4f * u, cx, cy + 10.6f * u, iconPaint)
        canvas.drawLine(cx - 4.4f * u, cy + 10.6f * u, cx + 4.4f * u, cy + 10.6f * u, iconPaint)
    }

    private fun drawToolbarLabel(canvas: Canvas) {
        textPaint.textAlign = Paint.Align.LEFT
        textPaint.textSize = dpF(13f)
        textPaint.typeface = mediumTypeface
        textPaint.setShadowLayer(dpF(2f), 0f, dpF(1f), 0xA0000000.toInt())
        val metrics = textPaint.fontMetrics
        val baseline = toolbarHeight / 2f - (metrics.ascent + metrics.descent) / 2f
        val message = statusMessage
        if (message.isNullOrEmpty()) {
            textPaint.color = withAlpha(KEY_TEXT, 72)
            canvas.drawText("Buffy Keys", sidePad + dpF(8f), baseline, textPaint)
        } else {
            // Short plain message in place of the app name, fitted to the space left of the buttons.
            textPaint.color = if (listening) AMBER else KEY_TEXT
            val maxWidth = micRect.left - sidePad - dpF(12f)
            var shown = message.orEmpty()
            if (textPaint.measureText(shown) > maxWidth) {
                while (shown.length > 1 && textPaint.measureText(shown + "…") > maxWidth) {
                    shown = shown.dropLast(1)
                }
                shown = shown.trimEnd() + "…"
            }
            canvas.drawText(shown, sidePad + dpF(8f), baseline, textPaint)
        }
        textPaint.clearShadowLayer()
        textPaint.textAlign = Paint.Align.CENTER
    }

    private fun drawPopup(canvas: Canvas, hit: Hit, symbol: String) {
        val rect = hit.rect
        val popupWidth = max(rect.width() + dpF(14f), dpF(46f))
        val popupHeight = rect.height() + dpF(14f)
        var left = rect.centerX() - popupWidth / 2f
        left = left.coerceIn(dpF(4f), width - dpF(4f) - popupWidth)
        var top = rect.top - popupHeight - dpF(3f)
        if (top < dpF(4f)) top = rect.bottom + dpF(3f)
        popupRect.set(left, top, left + popupWidth, top + popupHeight)

        fillPaint.style = Paint.Style.FILL
        fillPaint.color = withAlpha(AMBER, 96)
        canvas.drawRoundRect(popupRect, dpF(12f), dpF(12f), fillPaint)

        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = min(rect.height() * 0.55f, dpF(28f))
        textPaint.color = AMBER_INK
        textPaint.typeface = mediumTypeface
        textPaint.clearShadowLayer()
        val metrics = textPaint.fontMetrics
        val baseline = popupRect.centerY() - (metrics.ascent + metrics.descent) / 2f
        canvas.drawText(symbol, popupRect.centerX(), baseline, textPaint)
    }

    companion object {
        private const val LONG_PRESS_MS = 380L
        private val KEY_FILL = 0xFF1C2328.toInt()
        private val SPECIAL_FILL = 0xFF11171A.toInt()
        private val BORDER = 0xFF3E4A51.toInt()
        private val KEY_TEXT = 0xFFF0F4F4.toInt()
        private val AMBER = 0xFFF5C26B.toInt()
        private val AMBER_INK = 0xFF201703.toInt()
    }
}
