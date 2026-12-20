package com.buffy.keys.core

/** How the keyboard background is made. */
enum class BackgroundMode { PICTURE, COLOR }

/**
 * Key height is a slider in dp. The lowest key is clearly shorter than the old
 * Short (44 dp); the default is lower too, close to a short Gboard keyboard.
 */
object KeyHeight {
    const val MIN_DP = 28
    const val MAX_DP = 64
    const val DEFAULT_DP = 40

    /** Android's density-independent pixel is 1/160 inch, so 1 dp is about 0.15875 mm. */
    const val MM_PER_DP = 25.4f / 160f

    fun clamp(dp: Int): Int = dp.coerceIn(MIN_DP, MAX_DP)

    fun mm(dp: Int): Float = dp * MM_PER_DP

    fun label(dp: Int): String {
        val safe = clamp(dp)
        val tenths = Math.round(mm(safe) * 10f)
        return "$safe dp · ${tenths / 10}.${tenths % 10} mm"
    }

    /** Total keyboard height in dp without the gesture bar: toolbar, pads, rows and gaps. */
    fun keyboardHeightDp(dp: Int, rows: Int = 4): Int = keyboardHeightDp(dp.toFloat(), rows).toInt()

    /** Same height as a float, for the live preview that scales the real layout. */
    fun keyboardHeightDp(dp: Float, rows: Int = 4): Float =
        TOOLBAR_DP + TOP_PAD_DP + rows * dp + (rows - 1) * ROW_GAP_DP + BOTTOM_PAD_DP

    private const val TOOLBAR_DP = 38
    private const val TOP_PAD_DP = 4
    private const val ROW_GAP_DP = 5
    private const val BOTTOM_PAD_DP = 6
}

/**
 * Preview layout helpers. The preview keyboard always spans the full preview
 * width, like the real keyboard spans the phone. Only its height changes with
 * the key height, so the panel never gets narrower or shows the mock page at
 * its sides.
 */
object PreviewGeometry {
    /** Reference width in dp used to keep the panel's proportions close to a phone. */
    const val KEYBOARD_WIDTH_DP = 393f

    /** Height of the fake page strip shown above the keyboard in the preview. */
    const val FAKE_PAGE_DP = 30f

    fun rows(showNumberRow: Boolean): Int = if (showNumberRow) 5 else 4

    /** Scale from real keyboard dp to preview pixels. It depends only on the preview width. */
    fun scale(widthPx: Float, density: Float): Float {
        if (widthPx <= 0f || density <= 0f) return 0f
        return widthPx / (KEYBOARD_WIDTH_DP * density)
    }

    /** Keyboard panel height in pixels at the given preview width. It grows with key height only. */
    fun panelHeightPx(widthPx: Float, density: Float, keyHeightDp: Int, showNumberRow: Boolean): Float {
        val heightDp = KeyHeight.keyboardHeightDp(keyHeightDp.toFloat(), rows(showNumberRow))
        return scale(widthPx, density) * heightDp * density
    }

    /** Full preview height in pixels: the fake page strip plus the keyboard panel. */
    fun totalHeightPx(widthPx: Float, density: Float, keyHeightDp: Int, showNumberRow: Boolean): Float =
        FAKE_PAGE_DP * density + panelHeightPx(widthPx, density, keyHeightDp, showNumberRow)
}

/** Shape of each key. Square has true straight edges and no rounded corners. */
enum class KeyShape(val label: String, val cornerRadiusDp: Float) {
    ROUND("Round", 15f),
    SQUARE("Square", 0f),
}

/** Vibration length in milliseconds and motor strength from 1 to 255. */
enum class VibrationStrength(val durationMs: Long, val amplitude: Int, val label: String) {
    WEAK(12L, 70, "Weak"),
    NORMAL(20L, 140, "Normal"),
    STRONG(32L, 255, "Strong"),
}

data class ColorChoice(val name: String, val argb: Int)

/** Ink is first and is the dark default. */
val BACKGROUND_COLORS: List<ColorChoice> = listOf(
    ColorChoice("Ink", 0xFF0D1012.toInt()),
    ColorChoice("Midnight", 0xFF101B2D.toInt()),
    ColorChoice("Slate", 0xFF1F2933.toInt()),
    ColorChoice("Graphite", 0xFF262626.toInt()),
    ColorChoice("Ocean", 0xFF0F2A3F.toInt()),
    ColorChoice("Forest", 0xFF12291F.toInt()),
    ColorChoice("Plum", 0xFF2A1A33.toInt()),
    ColorChoice("Espresso", 0xFF2B1D16.toInt()),
    ColorChoice("Rose", 0xFF3A1D27.toInt()),
    ColorChoice("Sand", 0xFF3A3324.toInt()),
)

fun clampOpacity(value: Int): Int = value.coerceIn(0, 100)

/** Picture fit limits used by the picture editor. */
object PictureFit {
    const val MIN_ZOOM = 100
    const val MAX_ZOOM = 300
    const val MIN_ANGLE = -90
    const val MAX_ANGLE = 90
    const val MIN_OFFSET = -50
    const val MAX_OFFSET = 50

    fun clampZoom(value: Int): Int = value.coerceIn(MIN_ZOOM, MAX_ZOOM)
    fun clampAngle(value: Int): Int = value.coerceIn(MIN_ANGLE, MAX_ANGLE)
    fun clampOffset(value: Int): Int = value.coerceIn(MIN_OFFSET, MAX_OFFSET)
}

/**
 * Every look and typing choice for the keyboard. Dark is the default.
 * Opacity values are whole percentages from 0 (invisible) to 100 (solid).
 * Picture fit values are saved with the picture: zoom in percent (100 is the
 * fitted size), turn in degrees, and position in percent of the keyboard size.
 */
data class KeyboardSettings(
    val backgroundMode: BackgroundMode = BackgroundMode.COLOR,
    val backgroundColor: Int = BACKGROUND_COLORS.first().argb,
    val pictureOpacity: Int = 80,
    val pictureZoom: Int = 100,
    val pictureAngle: Int = 0,
    val pictureOffsetX: Int = 0,
    val pictureOffsetY: Int = 0,
    val keyOpacity: Int = 85,
    val keyHeightDp: Int = KeyHeight.DEFAULT_DP,
    val keyShape: KeyShape = KeyShape.ROUND,
    val keyBorder: Boolean = true,
    val keySound: Boolean = true,
    val vibration: Boolean = true,
    val vibrationStrength: VibrationStrength = VibrationStrength.NORMAL,
    val autoCapitalize: Boolean = true,
    val showNumberRow: Boolean = false,
) {
    fun sanitized(): KeyboardSettings = copy(
        pictureOpacity = clampOpacity(pictureOpacity),
        pictureZoom = PictureFit.clampZoom(pictureZoom),
        pictureAngle = PictureFit.clampAngle(pictureAngle),
        pictureOffsetX = PictureFit.clampOffset(pictureOffsetX),
        pictureOffsetY = PictureFit.clampOffset(pictureOffsetY),
        keyOpacity = clampOpacity(keyOpacity),
        keyHeightDp = KeyHeight.clamp(keyHeightDp),
        backgroundColor = backgroundColor or 0xFF000000.toInt(),
    )
}
