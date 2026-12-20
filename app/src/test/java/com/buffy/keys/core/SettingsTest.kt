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
        assertEquals(100, settings.pictureZoom)
        assertEquals(0, settings.pictureAngle)
        assertEquals(0, settings.pictureOffsetX)
        assertEquals(0, settings.pictureOffsetY)
        assertEquals(85, settings.keyOpacity)
        assertEquals(40, settings.keyHeightDp)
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
    fun keyHeightSliderGoesClearlyBelowTheOldShortHeight() {
        assertEquals(28, KeyHeight.MIN_DP)
        assertEquals(64, KeyHeight.MAX_DP)
        assertEquals(40, KeyHeight.DEFAULT_DP)
        assertEquals(28, KeyHeight.clamp(10))
        assertEquals(64, KeyHeight.clamp(200))
        assertEquals(41, KeyHeight.clamp(41))
        assertTrue(KeyHeight.MIN_DP < 44)
        assertTrue(KeyHeight.DEFAULT_DP < 52)
        assertEquals(28, KeyboardSettings(keyHeightDp = 5).sanitized().keyHeightDp)
        assertEquals(64, KeyboardSettings(keyHeightDp = 100).sanitized().keyHeightDp)
        // Keyboard height without the gesture bar: 4 rows at the smallest and largest.
        assertTrue(KeyHeight.keyboardHeightDp(KeyHeight.MIN_DP) < KeyHeight.keyboardHeightDp(KeyHeight.DEFAULT_DP))
        assertTrue(KeyHeight.keyboardHeightDp(KeyHeight.DEFAULT_DP) < KeyHeight.keyboardHeightDp(KeyHeight.MAX_DP))
        assertEquals("28 dp · 4.4 mm", KeyHeight.label(28))
    }

    @Test
    fun squareKeysHaveNoCornerRadiusAndRoundKeysKeepTheirs() {
        assertEquals(0f, KeyShape.SQUARE.cornerRadiusDp)
        assertEquals(15f, KeyShape.ROUND.cornerRadiusDp)
        assertEquals(listOf("Round", "Square"), KeyShape.values().map { it.label })
    }

    @Test
    fun previewKeyboardKeepsItsWidthAndGrowsTallerWithKeyHeight() {
        val density = 2.625f
        val widthPx = 988f
        // The width scale depends only on the preview width, never on key height.
        val scale = PreviewGeometry.scale(widthPx, density)
        assertEquals(widthPx / (PreviewGeometry.KEYBOARD_WIDTH_DP * density), scale, 0.0001f)
        val heights = listOf(KeyHeight.MIN_DP, KeyHeight.DEFAULT_DP, KeyHeight.MAX_DP)
        val panelHeights = heights.map { dp ->
            PreviewGeometry.panelHeightPx(widthPx, density, dp, showNumberRow = false)
        }
        assertTrue(panelHeights[0] < panelHeights[1])
        assertTrue(panelHeights[1] < panelHeights[2])
        for ((index, dp) in heights.withIndex()) {
            // Full-width panel: its height has the same ratio to its width as the real keyboard.
            val expectedRatio = KeyHeight.keyboardHeightDp(dp, 4) / PreviewGeometry.KEYBOARD_WIDTH_DP
            assertEquals(expectedRatio, panelHeights[index] / widthPx, 0.0001f)
            assertEquals(
                PreviewGeometry.FAKE_PAGE_DP * density + panelHeights[index],
                PreviewGeometry.totalHeightPx(widthPx, density, dp, showNumberRow = false),
                0.001f,
            )
        }
        // The number row adds height and still does not change the width.
        assertTrue(
            PreviewGeometry.panelHeightPx(widthPx, density, KeyHeight.DEFAULT_DP, showNumberRow = true) >
                panelHeights[1],
        )
    }

    @Test
    fun pictureFitIsClampedToItsLimits() {
        assertEquals(100, PictureFit.clampZoom(20))
        assertEquals(300, PictureFit.clampZoom(500))
        assertEquals(-90, PictureFit.clampAngle(-200))
        assertEquals(90, PictureFit.clampAngle(200))
        assertEquals(-50, PictureFit.clampOffset(-99))
        assertEquals(50, PictureFit.clampOffset(99))
        val cleaned = KeyboardSettings(
            pictureZoom = 1,
            pictureAngle = 400,
            pictureOffsetX = -999,
            pictureOffsetY = 999,
        ).sanitized()
        assertEquals(100, cleaned.pictureZoom)
        assertEquals(90, cleaned.pictureAngle)
        assertEquals(-50, cleaned.pictureOffsetX)
        assertEquals(50, cleaned.pictureOffsetY)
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
            pictureZoom = 180,
            pictureAngle = -25,
            pictureOffsetX = 12,
            pictureOffsetY = -9,
            keyOpacity = 20,
            keyHeightDp = 62,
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
        assertEquals(180, settings.pictureZoom)
        assertEquals(-25, settings.pictureAngle)
        assertEquals(12, settings.pictureOffsetX)
        assertEquals(-9, settings.pictureOffsetY)
        assertEquals(20, settings.keyOpacity)
        assertEquals(62, settings.keyHeightDp)
        assertEquals(KeyShape.SQUARE, settings.keyShape)
        assertFalse(settings.keyBorder)
        assertFalse(settings.keySound)
        assertFalse(settings.vibration)
        assertEquals(VibrationStrength.STRONG, settings.vibrationStrength)
        assertFalse(settings.autoCapitalize)
        assertTrue(settings.showNumberRow)
    }
}
