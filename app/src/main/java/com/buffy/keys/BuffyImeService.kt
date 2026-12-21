package com.buffy.keys

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.inputmethodservice.InputMethodService
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.text.InputType
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.inputmethod.EditorInfo
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.buffy.keys.core.KeyRole
import com.buffy.keys.core.KeyboardPage
import com.buffy.keys.core.KeyboardSettings
import com.buffy.keys.core.ShiftLogic
import com.buffy.keys.core.ShiftState
import com.buffy.keys.core.SwipePoint
import com.buffy.keys.core.VibrationStrength

/**
 * The real Android keyboard service. It commits text through InputConnection.
 * There is no network code here and no INTERNET permission in the manifest.
 */
class BuffyImeService : InputMethodService(), KeyboardView.Listener {
    private lateinit var prefs: KeyboardPrefs
    private var vaultBarSlot: FrameLayout? = null
    private var pendingVaultBar: View? = null
    private var keyboardView: KeyboardView? = null

    private var settings = KeyboardSettings()
    private var backgroundBitmap: Bitmap? = null
    private var backgroundStamp: Long = -1L

    private var shiftState = ShiftState.OFF
    private var autoShift = false
    private var shiftTapCount = 0
    private var shiftBurstStart = ShiftState.OFF
    private var lastShiftTapAt = 0L

    private val handler = Handler(Looper.getMainLooper())
    private var vibrator: Vibrator? = null
    private var audioManager: AudioManager? = null

    private val backspaceRepeat = object : Runnable {
        override fun run() {
            if (deleteBackwardOnce()) {
                handler.postDelayed(this, BACKSPACE_REPEAT_INTERVAL_MS)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        prefs = KeyboardPrefs(this)
        audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        vibrator = if (Build.VERSION.SDK_INT >= 31) {
            (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        makeWindowTransparent()
    }

    private fun makeWindowTransparent() {
        val dialog = window ?: return
        val windowObject = dialog.window ?: return
        windowObject.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        windowObject.setDimAmount(0f)
        windowObject.decorView.setBackgroundColor(Color.TRANSPARENT)
    }

    override fun onCreateInputView(): View {
        makeWindowTransparent()
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.TRANSPARENT)
        }

        // PIECE 2 HOOK: the vault bar sits in this slot, above the toolbar and keys.
        val slot = FrameLayout(this).apply {
            setBackgroundColor(Color.TRANSPARENT)
            visibility = View.GONE
        }
        container.addView(
            slot,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )

        val view = KeyboardView(this).apply { listener = this@BuffyImeService }
        container.addView(
            view,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )

        // Leave room for the gesture bar under the keys on Android 11 and newer.
        if (Build.VERSION.SDK_INT >= 30) {
            container.setOnApplyWindowInsetsListener { _, insets ->
                view.bottomInsetPx = insets.getInsets(WindowInsets.Type.navigationBars()).bottom
                insets
            }
            container.requestApplyInsets()
        }

        vaultBarSlot = slot
        keyboardView = view
        pendingVaultBar?.let { attachVaultBar(it) }

        reloadLook()
        view.page = KeyboardPage.LETTERS
        syncShiftToView()
        return container
    }

    /* --------------------------------------------------------- vault bar hook */

    /**
     * PIECE 2 HOOK: attach the future vault bar here. It appears in the slot
     * above the keyboard toolbar and keys. The slot stays GONE and takes no
     * space until a view is attached. Piece 1 does not build any vault UI.
     */
    fun attachVaultBar(view: View) {
        pendingVaultBar = view
        val slot = vaultBarSlot ?: return
        slot.removeAllViews()
        slot.addView(
            view,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )
        slot.visibility = View.VISIBLE
    }

    fun detachVaultBar() {
        pendingVaultBar = null
        val slot = vaultBarSlot ?: return
        slot.removeAllViews()
        slot.visibility = View.GONE
    }

    /* ------------------------------------------------------------- lifecycle */

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        makeWindowTransparent()
        reloadLook()
        handler.removeCallbacks(backspaceRepeat)
        keyboardView?.cancelPresses()
        keyboardView?.page = KeyboardPage.LETTERS
        resetShiftForInput(info)
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        handler.removeCallbacks(backspaceRepeat)
        keyboardView?.cancelPresses()
        super.onFinishInputView(finishingInput)
    }

    override fun onWindowHidden() {
        handler.removeCallbacks(backspaceRepeat)
        keyboardView?.cancelPresses()
        super.onWindowHidden()
    }

    override fun onDestroy() {
        handler.removeCallbacks(backspaceRepeat)
        backgroundBitmap?.recycle()
        backgroundBitmap = null
        super.onDestroy()
    }

    /** Never take over the whole screen in landscape; the page stays visible above the keys. */
    override fun onEvaluateFullscreenMode(): Boolean = false

    private fun reloadLook() {
        settings = prefs.load()
        val file = BackgroundImage.file(this)
        val stamp = if (file.isFile && file.length() > 0L) {
            file.lastModified() * 31L + file.length()
        } else {
            0L
        }
        if (stamp != backgroundStamp) {
            backgroundStamp = stamp
            backgroundBitmap?.recycle()
            backgroundBitmap = if (stamp != 0L) BackgroundImage.load(this) else null
        }
        keyboardView?.applyLook(settings, backgroundBitmap)
    }

    /* ---------------------------------------------------------------- typing */

    override fun onText(text: String, role: KeyRole) {
        val connection = currentInputConnection ?: return
        connection.commitText(text, 1)
        feedback(role)
        shiftTapCount = 0
        lastShiftTapAt = 0L
        if (role == KeyRole.LETTER && shiftState != ShiftState.CAPS) {
            shiftState = ShiftState.OFF
            autoShift = false
        }
        updateAutoShift()
    }

    /**
     * A swipe across the letter keys. The offline word list inside the APK picks
     * the word; Shift gives a capital first letter and caps lock gives all capitals.
     * Nothing is sent anywhere: the word goes only into the current text field.
     */
    override fun onSwipe(
        path: List<SwipePoint>,
        keys: Map<Char, SwipePoint>,
        keyHeightPx: Float,
        start: Char,
        end: Char,
    ) {
        val decoder = SwipeDictionary.decoder(this, keys, keyHeightPx) ?: return
        val word = decoder.decode(path, start, end, limit = 1).firstOrNull() ?: return
        val output = when (shiftState) {
            ShiftState.OFF -> word
            ShiftState.SHIFT -> word.replaceFirstChar { it.uppercaseChar() }
            ShiftState.CAPS -> word.uppercase()
        }
        onText(output, KeyRole.LETTER)
    }

    override fun onBackspaceDown() {
        feedback(KeyRole.BACKSPACE)
        handler.removeCallbacks(backspaceRepeat)
        if (deleteBackwardOnce()) {
            handler.postDelayed(backspaceRepeat, BACKSPACE_REPEAT_DELAY_MS)
        }
    }

    override fun onBackspaceUp() {
        handler.removeCallbacks(backspaceRepeat)
    }

    /** Deletes one character before the cursor. Returns false when nothing was deleted. */
    private fun deleteBackwardOnce(): Boolean {
        val connection = currentInputConnection ?: return false
        val selected = connection.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            connection.commitText("", 1)
        } else {
            val before = connection.getTextBeforeCursor(2, 0)
            if (before.isNullOrEmpty()) return false
            val deleted = runCatching {
                connection.deleteSurroundingTextInCodePoints(1, 0)
            }.getOrDefault(false)
            if (!deleted) {
                val fallback = runCatching { connection.deleteSurroundingText(1, 0) }
                    .getOrDefault(false)
                if (!fallback) return false
            }
        }
        shiftTapCount = 0
        lastShiftTapAt = 0L
        updateAutoShift()
        return true
    }

    override fun onEnter() {
        feedback(KeyRole.ENTER)
        val handled = runCatching { sendDefaultEditorAction(true) }.getOrDefault(false)
        if (!handled) currentInputConnection?.commitText("\n", 1)
        shiftTapCount = 0
        lastShiftTapAt = 0L
        updateAutoShift()
    }

    override fun onShift() {
        feedback(KeyRole.SHIFT)
        if (shiftState == ShiftState.CAPS) {
            shiftState = ShiftState.OFF
            shiftTapCount = 0
            lastShiftTapAt = 0L
            autoShift = false
        } else {
            val now = SystemClock.uptimeMillis()
            if (now - lastShiftTapAt > ShiftLogic.DOUBLE_TAP_MS) {
                shiftTapCount = 0
                shiftBurstStart = shiftState
            }
            shiftTapCount += 1
            lastShiftTapAt = now
            shiftState = ShiftLogic.afterShiftTap(shiftState, shiftTapCount, shiftBurstStart)
            autoShift = false
        }
        syncShiftToView()
    }

    override fun onTogglePage() {
        feedback(KeyRole.SYMBOLS)
        val view = keyboardView ?: return
        view.page = if (view.page == KeyboardPage.LETTERS) {
            KeyboardPage.SYMBOLS
        } else {
            KeyboardPage.LETTERS
        }
        if (view.page == KeyboardPage.LETTERS) {
            shiftTapCount = 0
            lastShiftTapAt = 0L
            updateAutoShift()
        }
    }

    override fun onOpenSettings() {
        feedback(KeyRole.GEAR)
        val intent = Intent(this, SettingsActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        runCatching { startActivity(intent) }
    }

    /* ------------------------------------------------------------ auto shift */

    private fun resetShiftForInput(info: EditorInfo?) {
        shiftTapCount = 0
        lastShiftTapAt = 0L
        autoShift = false
        val type = info?.inputType ?: 0
        val isText = (type and InputType.TYPE_MASK_CLASS) == InputType.TYPE_CLASS_TEXT
        if (isText && (type and InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS) != 0) {
            shiftState = ShiftState.CAPS
            syncShiftToView()
        } else {
            shiftState = ShiftState.OFF
            updateAutoShift(info)
        }
    }

    private fun autoCapAllowed(info: EditorInfo?): Boolean {
        if (!settings.autoCapitalize) return false
        val type = info?.inputType ?: return false
        if ((type and InputType.TYPE_MASK_CLASS) != InputType.TYPE_CLASS_TEXT) return false
        return when (type and InputType.TYPE_MASK_VARIATION) {
            InputType.TYPE_TEXT_VARIATION_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
            InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS,
            InputType.TYPE_TEXT_VARIATION_URI,
            InputType.TYPE_TEXT_VARIATION_FILTER,
            -> false
            else -> true
        }
    }

    private fun updateAutoShift(info: EditorInfo? = currentInputEditorInfo) {
        if (shiftState == ShiftState.CAPS) {
            autoShift = false
            syncShiftToView()
            return
        }
        val before = currentInputConnection?.getTextBeforeCursor(32, 0)
        val shouldShift = autoCapAllowed(info) && ShiftLogic.atSentenceStart(before)
        shiftState = if (shouldShift) ShiftState.SHIFT else ShiftState.OFF
        autoShift = shouldShift
        syncShiftToView()
    }

    private fun syncShiftToView() {
        keyboardView?.shiftState = shiftState
    }

    /* -------------------------------------------------------------- feedback */

    private fun feedback(role: KeyRole) {
        if (settings.keySound) {
            val effect = when (role) {
                KeyRole.SPACE -> AudioManager.FX_KEYPRESS_SPACEBAR
                KeyRole.BACKSPACE -> AudioManager.FX_KEYPRESS_DELETE
                KeyRole.ENTER -> AudioManager.FX_KEYPRESS_RETURN
                else -> AudioManager.FX_KEYPRESS_STANDARD
            }
            runCatching { audioManager?.playSoundEffect(effect) }
        }
        if (settings.vibration) vibrate(settings.vibrationStrength)
    }

    private fun vibrate(strength: VibrationStrength) {
        val device = vibrator ?: return
        if (!device.hasVibrator()) return
        runCatching {
            val amplitude = if (device.hasAmplitudeControl()) {
                strength.amplitude
            } else {
                VibrationEffect.DEFAULT_AMPLITUDE
            }
            device.vibrate(VibrationEffect.createOneShot(strength.durationMs, amplitude))
        }
    }

    override fun onLongPressHaptic() {
        if (settings.vibration) vibrate(VibrationStrength.WEAK)
    }

    companion object {
        private const val BACKSPACE_REPEAT_DELAY_MS = 380L
        private const val BACKSPACE_REPEAT_INTERVAL_MS = 55L
    }
}
