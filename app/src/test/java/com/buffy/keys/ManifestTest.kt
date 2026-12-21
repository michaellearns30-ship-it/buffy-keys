package com.buffy.keys

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ManifestTest {
    private val manifest: String by lazy {
        val direct = File("src/main/AndroidManifest.xml")
        val file = if (direct.isFile) direct else File("app/src/main/AndroidManifest.xml")
        file.readText()
    }

    @Test
    fun theOnlyPermissionsAreVibrationAndMicrophone() {
        val permissions = Regex("uses-permission[^>]*android:name=\"([^\"]+)\"")
            .findAll(manifest)
            .map { it.groupValues[1] }
            .toList()
        assertEquals(
            listOf("android.permission.VIBRATE", "android.permission.RECORD_AUDIO"),
            permissions,
        )
    }

    @Test
    fun thereIsNoInternetOrNetworkPermission() {
        assertFalse(manifest.contains("android.permission.INTERNET"))
        assertFalse(manifest.contains("android.permission.ACCESS_NETWORK_STATE"))
        assertFalse(manifest.contains("android.permission.ACCESS_WIFI_STATE"))
    }

    @Test
    fun theKeyboardCanSeeTheSpeechService() {
        assertTrue(manifest.contains("android.speech.RecognitionService"))
        assertTrue(manifest.contains("<queries>"))
    }

    @Test
    fun thePermissionWindowIsPrivateAndHiddenFromRecents() {
        assertTrue(manifest.contains("android:name=\".VoicePermissionActivity\""))
        val activity = manifest.substringAfter("android:name=\".VoicePermissionActivity\"")
            .substringBefore("/>")
        assertTrue(activity.contains("android:exported=\"false\""))
        assertTrue(activity.contains("android:excludeFromRecents=\"true\""))
    }

    @Test
    fun theKeyboardServiceIsDeclaredAsAnInputMethod() {
        assertTrue(manifest.contains("android:name=\".BuffyImeService\""))
        assertTrue(manifest.contains("android.permission.BIND_INPUT_METHOD"))
        assertTrue(manifest.contains("android.view.InputMethod"))
        assertTrue(manifest.contains("@xml/method"))
    }
}
