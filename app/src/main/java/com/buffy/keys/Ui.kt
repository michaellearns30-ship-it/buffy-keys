package com.buffy.keys

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.View
import android.view.Window
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

val COLOR_INK: Int = 0xFF0D1012.toInt()
val COLOR_PANEL: Int = 0xFF151A1D.toInt()
val COLOR_PANEL_2: Int = 0xFF1B2226.toInt()
val COLOR_LINE: Int = 0xFF2A3339.toInt()
val COLOR_TEXT: Int = 0xFFF0F4F4.toInt()
val COLOR_MUTED: Int = 0xFF9AA8AD.toInt()
val COLOR_AMBER: Int = 0xFFF5C26B.toInt()
val COLOR_AMBER_INK: Int = 0xFF201703.toInt()
val COLOR_DANGER: Int = 0xFFFF8F7D.toInt()
val COLOR_OK: Int = 0xFF8FE0B6.toInt()

fun Context.dp(value: Int): Int = (value * resources.displayMetrics.density + 0.5f).toInt()

fun Context.dpF(value: Float): Float = value * resources.displayMetrics.density

fun View.dp(value: Int): Int = context.dp(value)

fun View.dpF(value: Float): Float = context.dpF(value)

fun roundedDrawable(
    fill: Int,
    radiusPx: Float,
    strokeColor: Int? = null,
    strokePx: Float = 0f,
): GradientDrawable = GradientDrawable().apply {
    shape = GradientDrawable.RECTANGLE
    setColor(fill)
    cornerRadius = radiusPx
    if (strokeColor != null && strokePx > 0f) {
        setStroke(strokePx.toInt().coerceAtLeast(1), strokeColor)
    }
}

fun Context.textView(
    text: String,
    sizeSp: Float,
    color: Int,
    bold: Boolean = false,
): TextView = TextView(this).apply {
    this.text = text
    textSize = sizeSp
    setTextColor(color)
    if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    setLineSpacing(0f, 1.12f)
}

fun Context.makeButton(text: String, primary: Boolean = false): Button =
    Button(this).apply {
        this.text = text
        isAllCaps = false
        textSize = 15f
        minHeight = dp(48)
        minimumHeight = dp(48)
        setPadding(dp(16), dp(8), dp(16), dp(8))
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setTextColor(if (primary) COLOR_AMBER_INK else COLOR_TEXT)
        background = roundedDrawable(
            if (primary) COLOR_AMBER else COLOR_PANEL_2,
            dpF(12f),
            if (primary) COLOR_AMBER else COLOR_LINE,
            dpF(1f),
        )
        backgroundTintList = null
        stateListAnimator = null
        elevation = 0f
    }

/** Lets the page draw behind the status bar and navigation bar on Android 11 and newer. */
fun Window.useEdgeToEdge() {
    statusBarColor = Color.TRANSPARENT
    navigationBarColor = Color.TRANSPARENT
    if (Build.VERSION.SDK_INT >= 30) {
        decorView
        setDecorFitsSystemWindows(false)
        insetsController?.setSystemBarsAppearance(
            0,
            WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
        )
    }
}

/** Adds status bar and navigation bar padding to a scrolling page on Android 11 and newer. */
fun applySystemBars(
    scroll: ScrollView,
    content: LinearLayout,
    sidePadDp: Float,
    bottomPadDp: Float,
) {
    if (Build.VERSION.SDK_INT < 30) return
    val context = scroll.context
    scroll.setOnApplyWindowInsetsListener { _, insets ->
        val bars = insets.getInsets(
            WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout(),
        )
        scroll.setPadding(0, bars.top, 0, 0)
        val side = context.dpF(sidePadDp).toInt()
        val ime = insets.getInsets(WindowInsets.Type.ime())
        // When the keyboard is open, leave room under the content so a focused
        // box can scroll up above even the tallest keyboard.
        content.setPadding(
            side,
            content.paddingTop,
            side,
            context.dpF(bottomPadDp).toInt() + maxOf(bars.bottom, ime.bottom),
        )
        if (ime.bottom > bars.bottom) {
            val bringIntoView = Runnable {
                val focused = scroll.findFocus() ?: return@Runnable
                if (focused === scroll) return@Runnable
                val loc = IntArray(2)
                focused.getLocationInWindow(loc)
                val visibleBottom = scroll.height - ime.bottom - context.dp(12)
                val overflow = loc[1] + focused.height - visibleBottom
                if (overflow > 0) scroll.smoothScrollBy(0, overflow)
            }
            scroll.post(bringIntoView)
            // The window can regain focus a little after the insets arrive
            // (for example after the settings screen closes). Try again then.
            scroll.postDelayed(bringIntoView, 250)
        }
        insets
    }
    scroll.requestApplyInsets()
}

/** Adds status bar padding to a pinned header and scroll padding under the content. */
fun applySystemBarsPinnedHeader(
    header: View,
    scroll: ScrollView,
    content: LinearLayout,
    sidePadDp: Float,
    bottomPadDp: Float,
) {
    if (Build.VERSION.SDK_INT < 30) return
    val context = scroll.context
    scroll.setOnApplyWindowInsetsListener { _, insets ->
        val bars = insets.getInsets(
            WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout(),
        )
        val side = context.dpF(sidePadDp).toInt()
        header.setPadding(side, bars.top, side, 0)
        val ime = insets.getInsets(WindowInsets.Type.ime())
        // When the keyboard is open, leave room under the content so a focused
        // box can scroll up above even the tallest keyboard.
        content.setPadding(
            side,
            content.paddingTop,
            side,
            context.dpF(bottomPadDp).toInt() + maxOf(bars.bottom, ime.bottom),
        )
        if (ime.bottom > bars.bottom) {
            val bringIntoView = Runnable {
                val focused = scroll.findFocus() ?: return@Runnable
                if (focused === scroll) return@Runnable
                val loc = IntArray(2)
                focused.getLocationInWindow(loc)
                val visibleBottom = scroll.height - ime.bottom - context.dp(12)
                val overflow = loc[1] + focused.height - visibleBottom
                if (overflow > 0) scroll.smoothScrollBy(0, overflow)
            }
            scroll.post(bringIntoView)
            scroll.postDelayed(bringIntoView, 250)
        }
        insets
    }
    scroll.requestApplyInsets()
}

fun withAlpha(color: Int, percent: Int): Int {
    val alpha = ((color ushr 24 and 0xFF) * percent.coerceIn(0, 100)) / 100
    return (alpha shl 24) or (color and 0x00FFFFFF)
}
