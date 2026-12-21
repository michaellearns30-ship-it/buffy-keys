package com.buffy.keys

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Bundle

/**
 * A tiny connection between the keyboard service and the permission dialog.
 * Both run in the same app process, so a plain callback object is enough.
 */
object VoiceBridge {
    /** Set by the keyboard before the permission window opens. Called once with the answer. */
    var listener: ((Boolean) -> Unit)? = null

    fun onPermissionResult(granted: Boolean) {
        val callback = listener
        listener = null
        callback?.invoke(granted)
    }
}

/**
 * Invisible window that asks for the microphone permission at the moment the
 * microphone key on the keyboard is tapped. The keyboard itself is a service
 * and cannot show the system permission dialog. This window shows no UI: the
 * dialog is the only thing that appears. It closes as soon as the answer is in.
 */
class VoicePermissionActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            VoiceBridge.onPermissionResult(true)
            finish()
            return
        }
        requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQUEST_MIC)
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQUEST_MIC) return
        val granted = grantResults.isNotEmpty() &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED
        VoiceBridge.onPermissionResult(granted)
        finish()
    }

    override fun onDestroy() {
        super.onDestroy()
        // Closed without an answer (for example the dialog was dismissed): treat as no.
        if (isFinishing && VoiceBridge.listener != null) VoiceBridge.onPermissionResult(false)
    }

    companion object {
        private const val REQUEST_MIC = 4101
    }
}
