package com.buffy.keys.core

/** How the keyboard background is made. */
enum class BackgroundMode { PICTURE, COLOR }

/** Key heights in dp. Short, normal, tall. */
enum class KeyHeight(val dp: Float, val label: String) {
    SHORT(44f, "Short"),
    NORMAL(52f, "Normal"),
    TALL(60f, "Tall"),
}

enum class KeyShape(val label: String) {
    ROUND("Round"),
    SQUARE("Square"),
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

/**
 * Every look and typing choice for the keyboard. Dark is the default.
 * Opacity values are whole percentages from 0 (invisible) to 100 (solid).
 */
data class KeyboardSettings(
    val backgroundMode: BackgroundMode = BackgroundMode.COLOR,
    val backgroundColor: Int = BACKGROUND_COLORS.first().argb,
    val pictureOpacity: Int = 80,
    val keyOpacity: Int = 85,
    val keyHeight: KeyHeight = KeyHeight.NORMAL,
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
        keyOpacity = clampOpacity(keyOpacity),
        backgroundColor = backgroundColor or 0xFF000000.toInt(),
    )
}
