package com.buffy.keys

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/**
 * The launcher screen: short setup steps, buttons that open Android's keyboard
 * settings, a test box for trying the keyboard, and the plain privacy line.
 */
class MainActivity : Activity() {
    private lateinit var statusText: TextView
    private lateinit var testField: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.useEdgeToEdge()
        @Suppress("DEPRECATION")
        window.statusBarColor = COLOR_INK
        @Suppress("DEPRECATION")
        window.navigationBarColor = COLOR_INK

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(COLOR_INK)
            clipToPadding = true
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(COLOR_INK)
            setPadding(dp(18), dp(20), dp(18), dp(28))
        }
        scroll.addView(
            content,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )
        setContentView(scroll)
        applySystemBars(scroll, content, 18f, 28f)

        content.addView(
            textView("PIECE 1 · TYPING", 12f, COLOR_AMBER, bold = true).apply {
                letterSpacing = 0.14f
            },
        )
        addSpaced(content, textView("Buffy Keys", 34f, COLOR_TEXT, bold = true), 4f)
        addSpaced(content, textView("A personal keyboard for Mike's phone.", 16f, COLOR_MUTED), 4f)

        statusText = textView("", 14f, COLOR_TEXT, bold = true).apply {
            setPadding(dp(14), dp(10), dp(14), dp(10))
        }
        addSpaced(content, statusText, 20f)

        // Turn-on steps.
        val steps = card()
        steps.addView(textView("Turn Buffy Keys on", 19f, COLOR_TEXT, bold = true))
        addSpaced(
            steps,
            textView("1. Tap “Open keyboard settings”.", 16f, COLOR_TEXT),
            12f,
        )
        addSpaced(
            steps,
            textView(
                "2. Go to Settings → System → Keyboards → Buffy Keys, and turn it on.",
                16f,
                COLOR_TEXT,
            ),
            8f,
        )
        addSpaced(
            steps,
            textView("3. Tap “Choose keyboard” and pick Buffy Keys.", 16f, COLOR_TEXT),
            8f,
        )
        addSpaced(
            steps,
            textView(
                "4. Tap the test box and type. The gear on the keyboard bar opens the look settings.",
                16f,
                COLOR_TEXT,
            ),
            8f,
        )
        addSpaced(
            steps,
            makeButton("Open keyboard settings", primary = true).apply {
                setOnClickListener { openKeyboardSettings() }
            },
            16f,
        )
        addSpaced(
            steps,
            makeButton("Choose keyboard").apply {
                setOnClickListener { chooseKeyboard() }
            },
            10f,
        )
        addSpaced(
            steps,
            makeButton("Keyboard look and feel").apply {
                setOnClickListener {
                    startActivity(Intent(this@MainActivity, SettingsActivity::class.java))
                }
            },
            10f,
        )
        addSpaced(content, steps, 18f)

        // Test box, so the keyboard can be tried without leaving the app.
        val tryCard = card()
        tryCard.addView(textView("Try it here", 18f, COLOR_TEXT, bold = true))
        addSpaced(
            tryCard,
            textView(
                "Tap the box and type a sentence. Slide across letter keys to swipe a word, or tap the mic in the keyboard bar to talk. The gear opens the look settings.",
                14f,
                COLOR_MUTED,
            ),
            4f,
        )
        testField = EditText(this).apply {
            contentDescription = "Try your keyboard here"
            tag = "buffy_test_field"
            hint = "Tap here and type a sentence."
            setHintTextColor(COLOR_MUTED)
            setTextColor(COLOR_TEXT)
            textSize = 17f
            inputType = InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or
                InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            imeOptions = EditorInfo.IME_FLAG_NO_EXTRACT_UI
            minHeight = dp(112)
            gravity = Gravity.TOP or Gravity.START
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = roundedDrawable(COLOR_PANEL_2, dpF(12f), COLOR_LINE, dpF(1f))
            backgroundTintList = null
        }
        addSpaced(tryCard, testField, 12f)
        addSpaced(content, tryCard, 14f)

        // About line and honest limits.
        val about = card()
        about.addView(textView("About", 18f, COLOR_TEXT, bold = true))
        addSpaced(about, textView(getString(R.string.about_line), 16f, COLOR_TEXT), 8f)
        addSpaced(
            about,
            textView(
                "Typing, looks, swipe typing and voice typing. Slide a finger from letter to letter to spell a word from the offline word list inside the app. Or tap the mic and speak: the phone's speech service turns speech into words. Swipe typing does not learn new words. No autocorrect and no suggestions yet. The vault bar will sit above the keys in a later piece.",
                14f,
                COLOR_MUTED,
            ),
            10f,
        )
        val version = runCatching {
            packageManager.getPackageInfo(packageName, 0).versionName
        }.getOrNull() ?: "0.5.1"
        addSpaced(about, textView("Buffy Keys v$version · piece 1", 13f, COLOR_MUTED), 12f)
        addSpaced(content, about, 14f)
    }

    override fun onResume() {
        super.onResume()
        updateStatus()
    }

    private fun updateStatus() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        val enabled = imm?.enabledInputMethodList?.any { it.packageName == packageName } == true
        val current = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.DEFAULT_INPUT_METHOD,
        )?.startsWith("$packageName/") == true

        val line: String
        val background: Int
        val ink: Int
        when {
            current -> {
                line = "Buffy Keys is the keyboard now."
                background = 0xFF17352A.toInt()
                ink = COLOR_OK
            }
            enabled -> {
                line = "Buffy Keys is on. Tap “Choose keyboard” and pick it."
                background = 0xFF332A17.toInt()
                ink = COLOR_AMBER
            }
            else -> {
                line = "Buffy Keys is not on yet. Use “Open keyboard settings” below."
                background = 0xFF3A1C18.toInt()
                ink = COLOR_DANGER
            }
        }
        statusText.text = line
        statusText.setTextColor(ink)
        statusText.background = roundedDrawable(background, dpF(12f), ink, dpF(1f))
    }

    private fun openKeyboardSettings() {
        try {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        } catch (_: Throwable) {
            Toast.makeText(this, "Could not open the keyboard settings screen.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun chooseKeyboard() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        if (imm == null) {
            openKeyboardSettings()
            return
        }
        try {
            imm.showInputMethodPicker()
        } catch (_: Throwable) {
            openKeyboardSettings()
        }
    }

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(16), dp(16), dp(16))
        background = roundedDrawable(COLOR_PANEL, dpF(16f), COLOR_LINE, dpF(1f))
    }

    private fun addSpaced(parent: LinearLayout, view: View, topDp: Float) {
        val params = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
        )
        params.topMargin = dpF(topDp).toInt()
        parent.addView(view, params)
    }
}
