package com.buffy.keys

import android.app.Activity
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import com.buffy.keys.core.BackgroundMode
import com.buffy.keys.core.KeyboardSettings
import com.buffy.keys.core.PictureFit
import kotlin.math.roundToInt

/**
 * Picture fit editor. It opens right after a picture is picked, or from
 * "Adjust fit and position" in the settings. Drag the preview to move the
 * picture, or use the sliders for zoom, turn and position. Apply saves the
 * picture and its fit; Cancel keeps the old picture and old fit.
 */
class PictureEditorActivity : Activity() {
    private lateinit var prefs: KeyboardPrefs
    private lateinit var preview: KeyboardPreviewView
    private var draft = KeyboardSettings()
    private var picture = arrayOfNulls<android.graphics.Bitmap>(1)
    private var isPending = false
    private var applied = false
    private val refreshers = mutableListOf<() -> Unit>()

    private var dragStartX = 0f
    private var dragStartY = 0f
    private var dragBaseX = 0
    private var dragBaseY = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.useEdgeToEdge()
        @Suppress("DEPRECATION")
        window.statusBarColor = COLOR_INK
        @Suppress("DEPRECATION")
        window.navigationBarColor = COLOR_INK

        prefs = KeyboardPrefs(this)
        // Always preview in picture mode so the picture and its fit are visible
        // even when the keyboard was on a solid colour before.
        draft = prefs.load().copy(backgroundMode = BackgroundMode.PICTURE)
        isPending = BackgroundImage.hasPendingPicture(this)
        val bitmap = if (isPending) {
            BackgroundImage.loadPending(this)
        } else {
            BackgroundImage.load(this)
        }
        if (bitmap == null) {
            BackgroundImage.discardPending(this)
            Toast.makeText(this, "No picture to fit.", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        picture[0] = bitmap

        // The preview stays pinned above the sliders so it changes as they move.
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(COLOR_INK)
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(COLOR_INK)
        }
        header.addView(textView("Fit your picture", 28f, COLOR_TEXT, bold = true))
        preview = KeyboardPreviewView(this)
        preview.set(draft, bitmap)
        addSpaced(header, preview, 8f, dp(240))
        root.addView(
            header,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(COLOR_INK)
            clipToPadding = true
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(COLOR_INK)
            setPadding(dp(18), dp(4), dp(18), dp(28))
        }
        scroll.addView(
            content,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )
        root.addView(
            scroll,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f,
            ),
        )
        setContentView(root)
        applySystemBarsPinnedHeader(header, scroll, content, 18f, 28f)

        addSpaced(
            content,
            textView(
                "Drag the preview to move the picture. Sliders change zoom and turn. Tap Apply to keep it, or Cancel to keep the old picture.",
                15f,
                COLOR_MUTED,
            ),
            4f,
        )

        preview.setOnTouchListener { view, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    view.parent.requestDisallowInterceptTouchEvent(true)
                    dragStartX = event.x
                    dragStartY = event.y
                    dragBaseX = draft.pictureOffsetX
                    dragBaseY = draft.pictureOffsetY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val panel = preview.panelRect()
                    if (panel.width() <= 0f || panel.height() <= 0f) return@setOnTouchListener true
                    val dx = ((event.x - dragStartX) / panel.width() * 100f).roundToInt()
                    val dy = ((event.y - dragStartY) / panel.height() * 100f).roundToInt()
                    updateDraft(
                        draft.copy(
                            pictureOffsetX = PictureFit.clampOffset(dragBaseX + dx),
                            pictureOffsetY = PictureFit.clampOffset(dragBaseY + dy),
                        ),
                    )
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    view.parent.requestDisallowInterceptTouchEvent(false)
                    true
                }
                else -> true
            }
        }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = roundedDrawable(COLOR_PANEL, dpF(16f), COLOR_LINE, dpF(1f))
        }
        addSlider(
            card,
            "Zoom (picture height)",
            "100% fits the picture to the keyboard. Up to 300% makes it bigger.",
            PictureFit.MIN_ZOOM,
            PictureFit.MAX_ZOOM,
            { draft.pictureZoom },
            { value -> updateDraft(draft.copy(pictureZoom = value)) },
            { value -> "$value%" },
        )
        addSlider(
            card,
            "Turn (angle)",
            "Negative turns left, positive turns right. From -90° to 90°.",
            PictureFit.MIN_ANGLE,
            PictureFit.MAX_ANGLE,
            { draft.pictureAngle },
            { value -> updateDraft(draft.copy(pictureAngle = value)) },
            { value -> "$value°" },
        )
        addSlider(
            card,
            "Move left or right",
            "Negative moves the picture left, positive moves it right.",
            PictureFit.MIN_OFFSET,
            PictureFit.MAX_OFFSET,
            { draft.pictureOffsetX },
            { value -> updateDraft(draft.copy(pictureOffsetX = value)) },
            { value -> signedPercent(value) },
        )
        addSlider(
            card,
            "Move up or down",
            "Negative moves the picture up, positive moves it down.",
            PictureFit.MIN_OFFSET,
            PictureFit.MAX_OFFSET,
            { draft.pictureOffsetY },
            { value -> updateDraft(draft.copy(pictureOffsetY = value)) },
            { value -> signedPercent(value) },
        )
        addSpaced(
            card,
            makeButton("Reset fit").apply {
                setOnClickListener {
                    updateDraft(
                        draft.copy(
                            pictureZoom = 100,
                            pictureAngle = 0,
                            pictureOffsetX = 0,
                            pictureOffsetY = 0,
                        ),
                    )
                }
            },
            18f,
        )
        addSpaced(content, card, 16f)

        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val cancel = makeButton("Cancel")
        val apply = makeButton("Apply", primary = true)
        actions.addView(cancel, LinearLayout.LayoutParams(0, dp(52), 1f))
        actions.addView(
            apply,
            LinearLayout.LayoutParams(0, dp(52), 1f).apply { marginStart = dp(10) },
        )
        addSpaced(content, actions, 20f)
        cancel.setOnClickListener { finish() }
        apply.setOnClickListener { applyFit() }

        refreshControls()
    }

    private fun updateDraft(newDraft: KeyboardSettings) {
        draft = newDraft.sanitized()
        refreshControls()
    }

    private fun refreshControls() {
        for (refresher in refreshers) refresher()
        preview.set(draft, picture[0])
    }

    private fun applyFit() {
        val saved = draft.copy(backgroundMode = BackgroundMode.PICTURE).sanitized()
        prefs.save(saved)
        if (isPending) BackgroundImage.commitPending(this)
        applied = true
        setResult(RESULT_OK)
        Toast.makeText(this, "Picture fit saved.", Toast.LENGTH_SHORT).show()
        finish()
    }

    override fun onDestroy() {
        if (!applied && isFinishing && !isChangingConfigurations) {
            BackgroundImage.discardPending(this)
        }
        super.onDestroy()
    }

    /* -------------------------------------------------------------- controls */

    private fun addSlider(
        parent: LinearLayout,
        title: String,
        hint: String,
        min: Int,
        max: Int,
        get: () -> Int,
        set: (Int) -> Unit,
        format: (Int) -> String,
    ) {
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val label = textView(title, 16f, COLOR_TEXT, bold = true)
        val valueLabel = textView(format(get()), 16f, COLOR_AMBER, bold = true)
        header.addView(
            label,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
        )
        header.addView(valueLabel)
        addSpaced(parent, header, 16f)

        val seek = SeekBar(this).apply {
            this.max = max - min
            progress = (get() - min).coerceIn(0, this.max)
            minimumHeight = dp(44)
            progressTintList = ColorStateList.valueOf(COLOR_AMBER)
            thumbTintList = ColorStateList.valueOf(COLOR_AMBER)
            progressBackgroundTintList = ColorStateList.valueOf(COLOR_LINE)
            contentDescription = title
        }
        addSpaced(parent, seek, 2f)
        addSpaced(parent, textView(hint, 13f, COLOR_MUTED), 0f)

        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) set(min + progress)
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {}

            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })
        refreshers += {
            val current = get()
            val wanted = (current - min).coerceIn(0, max - min)
            if (seek.progress != wanted) seek.progress = wanted
            valueLabel.text = format(current)
        }
    }

    private fun signedPercent(value: Int): String =
        if (value > 0) "+$value%" else "$value%"

    private fun addSpaced(parent: LinearLayout, view: View, topDp: Float, heightPx: Int? = null) {
        val params = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            heightPx ?: ViewGroup.LayoutParams.WRAP_CONTENT,
        )
        params.topMargin = dpF(topDp).toInt()
        parent.addView(view, params)
    }
}
