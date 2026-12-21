package com.buffy.keys

import android.app.Activity
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import com.buffy.keys.core.BACKGROUND_COLORS
import com.buffy.keys.core.BackgroundMode
import com.buffy.keys.core.KeyHeight
import com.buffy.keys.core.KeyShape
import com.buffy.keys.core.KeyboardSettings
import com.buffy.keys.core.VibrationStrength
import kotlin.math.min

/**
 * All look and typing choices. Each change saves at once and updates the
 * preview at the top of the screen. The keyboard reads the same choices next
 * time it opens.
 */
class SettingsActivity : Activity() {
    private lateinit var prefs: KeyboardPrefs
    private var settings = KeyboardSettings()
    private var background: Bitmap? = null
    private lateinit var preview: KeyboardPreviewView
    private lateinit var pictureInfo: TextView
    private lateinit var removePictureButton: Button
    private val refreshers = mutableListOf<() -> Unit>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.useEdgeToEdge()
        @Suppress("DEPRECATION")
        window.statusBarColor = COLOR_INK
        @Suppress("DEPRECATION")
        window.navigationBarColor = COLOR_INK

        prefs = KeyboardPrefs(this)
        // Any picture left in the pending file was never applied (for example,
        // the editor was closed by the system). Drop it so the old picture stays.
        BackgroundImage.discardPending(this)
        settings = prefs.load()
        if (settings.backgroundMode == BackgroundMode.PICTURE && !BackgroundImage.hasPicture(this)) {
            settings = settings.copy(backgroundMode = BackgroundMode.COLOR)
            prefs.save(settings)
        }
        background = BackgroundImage.load(this)

        // The preview stays pinned at the top so it changes while sliders below move.
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(COLOR_INK)
        }
        val header = FrameLayout(this).apply { setBackgroundColor(COLOR_INK) }
        preview = KeyboardPreviewView(this)
        preview.set(settings, background)
        header.addView(
            preview,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply { gravity = Gravity.BOTTOM },
        )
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

        content.addView(textView("Buffy Keys settings", 28f, COLOR_TEXT, bold = true))
        addSpaced(
            content,
            textView("Changes save as you make them. Open the keyboard again to see them.", 15f, COLOR_MUTED),
            6f,
        )

        buildBackgroundCard(content)
        buildKeysCard(content)
        buildTypingCard(content)
        buildAboutCard(content)

        addSpaced(
            content,
            makeButton("Done", primary = true).apply { setOnClickListener { finish() } },
            20f,
        )
        refreshControls()
    }

    /* ------------------------------------------------------------- background */

    private fun buildBackgroundCard(parent: LinearLayout) {
        val card = card()
        card.addView(sectionTitle("Background"))

        val modeRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val pictureChip = makeButton("Picture")
        val colorChip = makeButton("Solid colour")
        modeRow.addView(pictureChip, LinearLayout.LayoutParams(0, dp(48), 1f))
        modeRow.addView(
            colorChip,
            LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginStart = dp(8) },
        )
        addSpaced(card, modeRow, 12f)

        pictureChip.setOnClickListener {
            if (BackgroundImage.hasPicture(this)) {
                change(settings.copy(backgroundMode = BackgroundMode.PICTURE))
            } else {
                pickPicture()
            }
        }
        colorChip.setOnClickListener {
            change(settings.copy(backgroundMode = BackgroundMode.COLOR))
        }
        refreshers += {
            val hasPicture = BackgroundImage.hasPicture(this)
            styleChip(
                pictureChip,
                settings.backgroundMode == BackgroundMode.PICTURE && hasPicture,
            )
            styleChip(
                colorChip,
                settings.backgroundMode == BackgroundMode.COLOR || !hasPicture,
            )
        }

        val pictureRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val chooseButton = makeButton("Choose picture")
        removePictureButton = makeButton("Remove picture")
        pictureRow.addView(chooseButton, LinearLayout.LayoutParams(0, dp(48), 1f))
        pictureRow.addView(
            removePictureButton,
            LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginStart = dp(8) },
        )
        addSpaced(card, pictureRow, 10f)
        val adjustButton = makeButton("Adjust fit and position")
        addSpaced(card, adjustButton, 10f)
        chooseButton.setOnClickListener { pickPicture() }
        adjustButton.setOnClickListener { openFitEditor() }
        removePictureButton.setOnClickListener {
            BackgroundImage.delete(this)
            background = null
            change(settings.copy(backgroundMode = BackgroundMode.COLOR), reloadPicture = true)
            Toast.makeText(this, "Picture removed.", Toast.LENGTH_SHORT).show()
        }

        pictureInfo = textView("", 13f, COLOR_MUTED)
        addSpaced(card, pictureInfo, 8f)
        refreshers += {
            val hasPicture = BackgroundImage.hasPicture(this)
            pictureInfo.text = if (hasPicture) {
                "Picture chosen. Fit: zoom ${settings.pictureZoom}%, turn ${settings.pictureAngle}°, " +
                    "move ${signedPercent(settings.pictureOffsetX)} left/right and " +
                    "${signedPercent(settings.pictureOffsetY)} up/down. " +
                    "Picture mode shows it at ${settings.pictureOpacity}%."
            } else {
                "No picture chosen yet. Pick one from this phone, then fit it in the editor."
            }
            removePictureButton.isEnabled = hasPicture
            removePictureButton.alpha = if (hasPicture) 1f else 0.45f
            adjustButton.isEnabled = hasPicture
            adjustButton.alpha = if (hasPicture) 1f else 0.45f
        }

        addSpaced(card, textView("Solid colour", 16f, COLOR_TEXT, bold = true), 18f)
        addSpaced(card, textView("Tap a colour. The keyboard is dark by default.", 13f, COLOR_MUTED), 2f)
        val swatchBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        for (chunk in BACKGROUND_COLORS.chunked(5)) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            for (choice in chunk) {
                val swatch = SwatchView(this, choice.argb, choice.name)
                swatch.setOnClickListener {
                    change(
                        settings.copy(
                            backgroundMode = BackgroundMode.COLOR,
                            backgroundColor = choice.argb,
                        ),
                    )
                }
                row.addView(swatch, LinearLayout.LayoutParams(0, dp(48), 1f))
                refreshers += {
                    swatch.isChosen =
                        settings.backgroundMode == BackgroundMode.COLOR &&
                            settings.backgroundColor == choice.argb
                }
            }
            swatchBox.addView(row)
        }
        addSpaced(card, swatchBox, 8f)

        addSlider(
            card,
            "Picture opacity",
            "0 hides the picture (or the colour in solid mode). 100 is solid. Lower values let the page behind show through.",
            get = { settings.pictureOpacity },
            set = { value -> change(settings.copy(pictureOpacity = value)) },
        )
        addSlider(
            card,
            "Key opacity",
            "0 lets the page show straight through the keys. 100 makes the keys solid.",
            get = { settings.keyOpacity },
            set = { value -> change(settings.copy(keyOpacity = value)) },
        )
        addSpaced(parent, card, 14f)
    }

    /* ------------------------------------------------------------------- keys */

    private fun buildKeysCard(parent: LinearLayout) {
        val card = card()
        card.addView(sectionTitle("Keys"))

        addSlider(
            card,
            "Key height",
            "Drag shorter or taller and watch the preview above. " +
                "Smallest ${KeyHeight.label(KeyHeight.MIN_DP)}. " +
                "Largest ${KeyHeight.label(KeyHeight.MAX_DP)}. " +
                "Default ${KeyHeight.label(KeyHeight.DEFAULT_DP)}.",
            min = KeyHeight.MIN_DP,
            max = KeyHeight.MAX_DP,
            get = { settings.keyHeightDp },
            set = { value -> change(settings.copy(keyHeightDp = value)) },
            format = { value -> KeyHeight.label(value) },
        )
        addChoiceRow(
            card,
            "Key shape",
            KeyShape.values().toList(),
            { it.label },
            { settings.keyShape },
            { value -> change(settings.copy(keyShape = value)) },
        )
        addSwitchRow(
            card,
            "Key border",
            "A thin outline around each key.",
            { settings.keyBorder },
            { value -> change(settings.copy(keyBorder = value)) },
        )
        addSwitchRow(
            card,
            "Key sound",
            "Plays the phone's key click sound.",
            { settings.keySound },
            { value -> change(settings.copy(keySound = value)) },
        )
        addSwitchRow(
            card,
            "Vibration",
            "A short buzz on each key press.",
            { settings.vibration },
            { value -> change(settings.copy(vibration = value)) },
        )
        addChoiceRow(
            card,
            "Vibration strength",
            VibrationStrength.values().toList(),
            { it.label },
            { settings.vibrationStrength },
            { value -> change(settings.copy(vibrationStrength = value)) },
        )
        addSpaced(parent, card, 14f)
    }

    /* ----------------------------------------------------------------- typing */

    private fun buildTypingCard(parent: LinearLayout) {
        val card = card()
        card.addView(sectionTitle("Typing"))
        addSwitchRow(
            card,
            "Auto-capitalise first letter",
            "Capital at the start of a field and after . ! ? or a new line. Off means lowercase unless you tap Shift.",
            { settings.autoCapitalize },
            { value -> change(settings.copy(autoCapitalize = value)) },
        )
        addSwitchRow(
            card,
            "Number row",
            "Shows 1 to 0 above the letters. Off by default.",
            { settings.showNumberRow },
            { value -> change(settings.copy(showNumberRow = value)) },
        )
        addSpaced(parent, card, 14f)
    }

    private fun buildAboutCard(parent: LinearLayout) {
        val card = card()
        card.addView(sectionTitle("About"))
        addSpaced(card, textView(getString(R.string.about_line), 16f, COLOR_TEXT), 8f)
        addSpaced(
            card,
            textView(
                "Typing, looks, swipe typing and voice typing. Slide a finger from letter to letter to spell a word from the offline word list inside the app. Or tap the mic and speak: the phone's speech service turns speech into words. Swipe typing does not learn new words. No autocorrect and no suggestions yet. The vault bar will sit above the keys in a later piece.",
                14f,
                COLOR_MUTED,
            ),
            10f,
        )
        addSpaced(parent, card, 14f)
    }

    /* -------------------------------------------------------------- controls */

    private fun addSlider(
        parent: LinearLayout,
        title: String,
        hint: String,
        get: () -> Int,
        set: (Int) -> Unit,
    ) {
        addSlider(
            parent = parent,
            title = title,
            hint = hint,
            min = 0,
            max = 100,
            get = get,
            set = set,
            format = { value -> "$value%" },
        )
    }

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

    private fun <T> addChoiceRow(
        parent: LinearLayout,
        title: String,
        values: List<T>,
        label: (T) -> String,
        current: () -> T,
        onSelect: (T) -> Unit,
    ) {
        addSpaced(parent, textView(title, 16f, COLOR_TEXT, bold = true), 16f)
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        for (value in values) {
            val chip = makeButton(label(value))
            chip.setOnClickListener { onSelect(value) }
            val params = LinearLayout.LayoutParams(0, dp(48), 1f)
            if (row.childCount > 0) params.marginStart = dp(8)
            row.addView(chip, params)
            refreshers += { styleChip(chip, current() == value) }
        }
        addSpaced(parent, row, 8f)
    }

    private fun addSwitchRow(
        parent: LinearLayout,
        title: String,
        hint: String,
        get: () -> Boolean,
        set: (Boolean) -> Unit,
    ) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val labels = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        labels.addView(textView(title, 16f, COLOR_TEXT))
        labels.addView(textView(hint, 13f, COLOR_MUTED))
        row.addView(
            labels,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(12)
            },
        )
        val toggle = Switch(this).apply {
            contentDescription = title
            showText = false
            minimumWidth = dp(52)
            minimumHeight = dp(48)
            thumbTintList = ColorStateList(
                arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                intArrayOf(COLOR_AMBER, COLOR_MUTED),
            )
            trackTintList = ColorStateList(
                arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                intArrayOf(0xFF6A5222.toInt(), COLOR_LINE),
            )
            isChecked = get()
        }
        row.addView(toggle, LinearLayout.LayoutParams(dp(56), dp(48)))
        toggle.setOnCheckedChangeListener { _, checked -> set(checked) }
        addSpaced(parent, row, 14f)
        refreshers += {
            val wanted = get()
            if (toggle.isChecked != wanted) toggle.isChecked = wanted
        }
    }

    private fun styleChip(button: Button, selected: Boolean) {
        button.background = roundedDrawable(
            if (selected) COLOR_AMBER else COLOR_PANEL_2,
            dpF(12f),
            if (selected) COLOR_AMBER else COLOR_LINE,
            dpF(1f),
        )
        button.backgroundTintList = null
        button.setTextColor(if (selected) COLOR_AMBER_INK else COLOR_TEXT)
    }

    private fun change(newSettings: KeyboardSettings, reloadPicture: Boolean = false) {
        settings = newSettings.sanitized()
        prefs.save(settings)
        if (reloadPicture) background = BackgroundImage.load(this)
        refreshControls()
    }

    private fun refreshControls() {
        for (refresher in refreshers) refresher()
        preview.set(settings, background)
    }

    private fun pickPicture() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
        }
        try {
            @Suppress("DEPRECATION")
            startActivityForResult(intent, REQUEST_PICK_PICTURE)
        } catch (_: Throwable) {
            Toast.makeText(this, "Could not open the picture picker.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openFitEditor() {
        if (!BackgroundImage.hasPicture(this) && !BackgroundImage.hasPendingPicture(this)) {
            Toast.makeText(this, "Pick a picture first.", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            @Suppress("DEPRECATION")
            startActivityForResult(
                Intent(this, PictureEditorActivity::class.java),
                REQUEST_EDIT_PICTURE,
            )
        } catch (_: Throwable) {
            Toast.makeText(this, "Could not open the picture editor.", Toast.LENGTH_SHORT).show()
        }
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_EDIT_PICTURE) {
            settings = prefs.load()
            background = BackgroundImage.load(this)
            if (settings.backgroundMode == BackgroundMode.PICTURE && background == null) {
                settings = settings.copy(backgroundMode = BackgroundMode.COLOR)
                prefs.save(settings)
            }
            refreshControls()
            return
        }
        if (requestCode != REQUEST_PICK_PICTURE || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        // Keep the new picture in a pending file until the fit editor's Apply.
        if (BackgroundImage.importFromUri(this, uri, BackgroundImage.pendingFile(this))) {
            openFitEditor()
        } else {
            Toast.makeText(this, "Could not open that picture.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun sectionTitle(title: String): TextView =
        textView(title, 19f, COLOR_TEXT, bold = true)

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(16), dp(16), dp(16))
        background = roundedDrawable(COLOR_PANEL, dpF(16f), COLOR_LINE, dpF(1f))
    }

    private fun addSpaced(parent: LinearLayout, view: View, topDp: Float, heightPx: Int? = null) {
        val params = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            heightPx ?: ViewGroup.LayoutParams.WRAP_CONTENT,
        )
        params.topMargin = dpF(topDp).toInt()
        parent.addView(view, params)
    }

    companion object {
        private const val REQUEST_PICK_PICTURE = 4101
        private const val REQUEST_EDIT_PICTURE = 4102
    }

    /** A circular solid-colour button with an amber ring when it is the chosen colour. */
    private class SwatchView(
        context: android.content.Context,
        private val color: Int,
        private val colorName: String,
    ) : View(context) {
        var isChosen: Boolean = false
            set(value) {
                if (field != value) {
                    field = value
                    invalidate()
                }
            }

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        init {
            contentDescription = "$colorName background colour"
            isClickable = true
            isFocusable = true
        }

        override fun onDraw(canvas: Canvas) {
            val cx = width / 2f
            val cy = height / 2f
            val radius = (min(width, height) / 2f) - dpF(5f)
            if (radius <= 0f) return
            paint.style = Paint.Style.FILL
            paint.color = color
            canvas.drawCircle(cx, cy, radius, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = dpF(1f)
            paint.color = 0x55FFFFFF
            canvas.drawCircle(cx, cy, radius, paint)
            if (isChosen) {
                paint.strokeWidth = dpF(3f)
                paint.color = COLOR_AMBER
                canvas.drawCircle(cx, cy, radius + dpF(2.5f), paint)
                paint.style = Paint.Style.FILL
                canvas.drawCircle(cx, cy, dpF(3f), paint)
            }
        }
    }
}
