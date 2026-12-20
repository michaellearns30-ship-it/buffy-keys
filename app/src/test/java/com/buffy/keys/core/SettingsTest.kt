package com.buffy.keys.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsTest {
    @Test
    fun defaultsAreDarkAndSafe() {
        val settings = KeyboardSettings()
        assertEquals(BackgroundMode.COLOR, settings.backgroundMode)
        assertEquals(0xFF0D1012.toInt(), settings.backgroundColor)
        assertEquals("Ink", BACKGROUND_COLORS.first().name)
        assertEquals(settings.backgroundColor, BACKGROUND_COLORS.first().argb)
        assertEquals(80, settings.pictureOpacity)
        assertEquals(85, settings.keyOpacity)
        assertEquals(KeyHeight.NORMAL, settings.keyHeight)
        assertEquals(KeyShape.ROUND, settings.keyShape)
        assertTrue(settings.keyBorder)
        assertTrue(settings.keySound)
        assertTrue(settings.vibration)
        assertEquals(VibrationStrength.NORMAL, settings.vibrationStrength)
        assertTrue(settings.autoCapitalize)
        assertFalse(settings.showNumberRow)
    }

    @Test
    fun opacityIsClampedToZeroThroughOneHundred() {
        assertEquals(0, clampOpacity(-40))
        assertEquals(0, clampOpacity(0))
        assertEquals(37, clampOpacity(37))
        assertEquals(100, clampOpacity(100))
        assertEquals(100, clampOpacity(250))
        val cleaned = KeyboardSettings(pictureOpacity = -3, keyOpacity = 900).sanitized()
        assertEquals(0, cleaned.pictureOpacity)
        assertEquals(100, cleaned.keyOpacity)
    }

    @Test
    fun coloursAreOpaqueAndDistinct() {
        assertEquals(10, BACKGROUND_COLORS.size)
        assertEquals(BACKGROUND_COLORS.size, BACKGROUND_COLORS.map { it.argb }.distinct().size)
        for (choice in BACKGROUND_COLORS) {
            assertEquals("${choice.name} must be opaque", 0xFF, (choice.argb ushr 24) and 0xFF)
        }
        val cleaned = KeyboardSettings(backgroundColor = 0x000D1012).sanitized()
        assertEquals(0xFF0D1012.toInt(), cleaned.backgroundColor)
    }

    @Test
    fun keyHeightsGoShortNormalTall() {
        assertEquals(44f, KeyHeight.SHORT.dp)
        assertEquals(52f, KeyHeight.NORMAL.dp)
        assertEquals(60f, KeyHeight.TALL.dp)
        assertTrue(KeyHeight.SHORT.dp < KeyHeight.NORMAL.dp)
        assertTrue(KeyHeight.NORMAL.dp < KeyHeight.TALL.dp)
    }

    @Test
    fun vibrationStrengthGoesWeakNormalStrong() {
        assertEquals(
            listOf("Weak", "Normal", "Strong"),
            VibrationStrength.values().map { it.label },
        )
        assertTrue(VibrationStrength.WEAK.durationMs < VibrationStrength.NORMAL.durationMs)
        assertTrue(VibrationStrength.NORMAL.durationMs < VibrationStrength.STRONG.durationMs)
        assertTrue(VibrationStrength.WEAK.amplitude < VibrationStrength.NORMAL.amplitude)
        assertTrue(VibrationStrength.NORMAL.amplitude < VibrationStrength.STRONG.amplitude)
    }

    @Test
    fun twoStatesAreKeptSeparate() {
        val settings = KeyboardSettings(
            backgroundMode = BackgroundMode.PICTURE,
            pictureOpacity = 55,
            keyOpacity = 20,
            keyHeight = KeyHeight.TALL,
            keyShape = KeyShape.SQUARE,
            keyBorder = false,
            keySound = false,
            vibration = false,
            vibrationStrength = VibrationStrength.STRONG,
            autoCapitalize = false,
            showNumberRow = true,
        ).sanitized()
        assertEquals(BackgroundMode.PICTURE, settings.backgroundMode)
        assertEquals(55, settings.pictureOpacity)
        assertEquals(20, settings.keyOpacity)
        assertEquals(KeyHeight.TALL, settings.keyHeight)
        assertEquals(KeyShape.SQUARE, settings.keyShape)
        assertFalse(settings.keyBorder)
        assertFalse(settings.keySound)
        assertFalse(settings.vibration)
        assertEquals(VibrationStrength.STRONG, settings.vibrationStrength)
        assertFalse(settings.autoCapitalize)
        assertTrue(settings.showNumberRow)
    }
}
