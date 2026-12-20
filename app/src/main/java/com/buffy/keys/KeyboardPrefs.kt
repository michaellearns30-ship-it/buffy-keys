package com.buffy.keys

import android.content.Context
import android.content.SharedPreferences
import com.buffy.keys.core.BackgroundMode
import com.buffy.keys.core.KeyHeight
import com.buffy.keys.core.KeyShape
import com.buffy.keys.core.KeyboardSettings
import com.buffy.keys.core.VibrationStrength

/** Saves the keyboard choices in this app's private storage. */
class KeyboardPrefs(context: Context) {
    private val appContext = context.applicationContext
    private val sp: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): KeyboardSettings {
        val defaults = KeyboardSettings()
        return KeyboardSettings(
            backgroundMode = enumOrDefault(sp.getString(KEY_BG_MODE, null), defaults.backgroundMode),
            backgroundColor = sp.getInt(KEY_BG_COLOR, defaults.backgroundColor),
            pictureOpacity = sp.getInt(KEY_PICTURE_OPACITY, defaults.pictureOpacity),
            pictureZoom = sp.getInt(KEY_PICTURE_ZOOM, defaults.pictureZoom),
            pictureAngle = sp.getInt(KEY_PICTURE_ANGLE, defaults.pictureAngle),
            pictureOffsetX = sp.getInt(KEY_PICTURE_OFFSET_X, defaults.pictureOffsetX),
            pictureOffsetY = sp.getInt(KEY_PICTURE_OFFSET_Y, defaults.pictureOffsetY),
            keyOpacity = sp.getInt(KEY_KEY_OPACITY, defaults.keyOpacity),
            // v0.1.0 saved an enum name in KEY_KEY_HEIGHT. It is ignored so the
            // new, lower default height applies after the update.
            keyHeightDp = sp.getInt(KEY_KEY_HEIGHT_DP, defaults.keyHeightDp),
            keyShape = enumOrDefault(sp.getString(KEY_KEY_SHAPE, null), defaults.keyShape),
            keyBorder = sp.getBoolean(KEY_KEY_BORDER, defaults.keyBorder),
            keySound = sp.getBoolean(KEY_KEY_SOUND, defaults.keySound),
            vibration = sp.getBoolean(KEY_VIBRATION, defaults.vibration),
            vibrationStrength = enumOrDefault(
                sp.getString(KEY_VIBRATION_STRENGTH, null),
                defaults.vibrationStrength,
            ),
            autoCapitalize = sp.getBoolean(KEY_AUTO_CAP, defaults.autoCapitalize),
            showNumberRow = sp.getBoolean(KEY_NUMBER_ROW, defaults.showNumberRow),
        ).sanitized()
    }

    fun save(settings: KeyboardSettings) {
        val clean = settings.sanitized()
        sp.edit()
            .putString(KEY_BG_MODE, clean.backgroundMode.name)
            .putInt(KEY_BG_COLOR, clean.backgroundColor)
            .putInt(KEY_PICTURE_OPACITY, clean.pictureOpacity)
            .putInt(KEY_PICTURE_ZOOM, clean.pictureZoom)
            .putInt(KEY_PICTURE_ANGLE, clean.pictureAngle)
            .putInt(KEY_PICTURE_OFFSET_X, clean.pictureOffsetX)
            .putInt(KEY_PICTURE_OFFSET_Y, clean.pictureOffsetY)
            .putInt(KEY_KEY_OPACITY, clean.keyOpacity)
            .putInt(KEY_KEY_HEIGHT_DP, KeyHeight.clamp(clean.keyHeightDp))
            .putString(KEY_KEY_SHAPE, clean.keyShape.name)
            .putBoolean(KEY_KEY_BORDER, clean.keyBorder)
            .putBoolean(KEY_KEY_SOUND, clean.keySound)
            .putBoolean(KEY_VIBRATION, clean.vibration)
            .putString(KEY_VIBRATION_STRENGTH, clean.vibrationStrength.name)
            .putBoolean(KEY_AUTO_CAP, clean.autoCapitalize)
            .putBoolean(KEY_NUMBER_ROW, clean.showNumberRow)
            .apply()
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String?, default: T): T =
        if (name == null) default else runCatching { enumValueOf<T>(name) }.getOrDefault(default)

    companion object {
        const val PREFS_NAME = "buffy_keys_settings"
        const val KEY_BG_MODE = "background_mode"
        const val KEY_BG_COLOR = "background_color"
        const val KEY_PICTURE_OPACITY = "picture_opacity"
        const val KEY_PICTURE_ZOOM = "picture_zoom"
        const val KEY_PICTURE_ANGLE = "picture_angle"
        const val KEY_PICTURE_OFFSET_X = "picture_offset_x"
        const val KEY_PICTURE_OFFSET_Y = "picture_offset_y"
        const val KEY_KEY_OPACITY = "key_opacity"
        const val KEY_KEY_HEIGHT = "key_height"
        const val KEY_KEY_HEIGHT_DP = "key_height_dp"
        const val KEY_KEY_SHAPE = "key_shape"
        const val KEY_KEY_BORDER = "key_border"
        const val KEY_KEY_SOUND = "key_sound"
        const val KEY_VIBRATION = "vibration"
        const val KEY_VIBRATION_STRENGTH = "vibration_strength"
        const val KEY_AUTO_CAP = "auto_capitalize"
        const val KEY_NUMBER_ROW = "number_row"
    }
}
