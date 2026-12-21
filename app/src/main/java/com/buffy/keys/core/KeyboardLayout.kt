package com.buffy.keys.core

/** What a key does when it is released. */
enum class KeyRole {
    LETTER,
    CHARACTER,
    NUMBER,
    SYMBOL,
    SHIFT,
    BACKSPACE,
    SYMBOLS,
    SPACE,
    ENTER,
    GEAR,
    MIC,
}

/**
 * One key, kept free of Android types so the layout can be unit tested.
 * [code] is the text committed for character keys. [alt] is the symbol typed on a long press.
 */
data class KeySpec(
    val id: String,
    val label: String,
    val code: String = "",
    val alt: String? = null,
    val role: KeyRole = KeyRole.CHARACTER,
    val weight: Float = 1f,
)

enum class KeyboardPage { LETTERS, SYMBOLS }

object KeyboardLayout {
    /** Long-press symbols on the QWERTY letters, in the usual phone-keyboard places. */
    val LETTER_ALTERNATES: Map<String, String> = mapOf(
        "q" to "1", "w" to "2", "e" to "3", "r" to "4", "t" to "5",
        "y" to "6", "u" to "7", "i" to "8", "o" to "9", "p" to "0",
        "a" to "@", "s" to "#", "d" to "$", "f" to "%", "g" to "&",
        "h" to "-", "j" to "+", "k" to "(", "l" to ")",
        "z" to "*", "x" to "\"", "c" to "'", "v" to ":", "b" to ";",
        "n" to "!", "m" to "?",
    )

    val NUMBER_ALTERNATES: Map<String, String> = mapOf(
        "1" to "!", "2" to "@", "3" to "#", "4" to "$", "5" to "%",
        "6" to "^", "7" to "&", "8" to "*", "9" to "(", "0" to ")",
    )

    private fun letterKeys(codes: String): List<KeySpec> = codes.map { character ->
        val text = character.toString()
        KeySpec(
            id = "letter_$text",
            label = text,
            code = text,
            alt = LETTER_ALTERNATES[text],
            role = KeyRole.LETTER,
        )
    }

    private fun digitKey(digit: String): KeySpec = KeySpec(
        id = "digit_$digit",
        label = digit,
        code = digit,
        alt = NUMBER_ALTERNATES[digit],
        role = KeyRole.NUMBER,
    )

    private fun symbolKey(symbol: String, alt: String? = null): KeySpec = KeySpec(
        id = "symbol_${symbol.codePointAt(0)}",
        label = symbol,
        code = symbol,
        alt = alt,
        role = KeyRole.SYMBOL,
    )

    private fun commaKey() = KeySpec("comma", ",", ",", "!", KeyRole.CHARACTER, 1f)
    private fun periodKey() = KeySpec("period", ".", ".", "?", KeyRole.CHARACTER, 1f)
    private fun spaceKey(weight: Float = 5f) =
        KeySpec("space", "space", " ", null, KeyRole.SPACE, weight)

    private val shiftKey = KeySpec("shift", "", role = KeyRole.SHIFT, weight = 1.5f)
    private val backspaceKey = KeySpec("backspace", "", role = KeyRole.BACKSPACE, weight = 1.5f)
    private val enterKey = KeySpec("enter", "", role = KeyRole.ENTER, weight = 1.5f)
    private val symbolsKey = KeySpec("symbols", "?123", role = KeyRole.SYMBOLS, weight = 1.5f)
    private val lettersKey = KeySpec("letters", "ABC", role = KeyRole.SYMBOLS, weight = 1.4f)

    /** Row 1 to 0, shown above the letters when the setting is on. */
    val NUMBER_ROW: List<KeySpec> = "1234567890".map { digitKey(it.toString()) }

    /** QWERTY rows, then Shift/Z-M/Backspace, then the bottom control row. */
    val LETTER_ROWS: List<List<KeySpec>> = listOf(
        letterKeys("qwertyuiop"),
        letterKeys("asdfghjkl"),
        listOf(shiftKey) + letterKeys("zxcvbnm") + backspaceKey,
        listOf(symbolsKey, commaKey(), spaceKey(5f), periodKey(), enterKey),
    )

    /** Numbers and common symbols. ABC returns to the letters page. */
    val SYMBOL_ROWS: List<List<KeySpec>> = listOf(
        "1234567890".map { digitKey(it.toString()) },
        listOf(
            symbolKey("@"), symbolKey("#"), symbolKey("$"), symbolKey("%"), symbolKey("&"),
            symbolKey("-", "_"), symbolKey("+", "="), symbolKey("(", "["), symbolKey(")", "]"),
            symbolKey("/", "\\"),
        ),
        listOf(
            symbolKey("*"), symbolKey("\""), symbolKey("'"), symbolKey(":"), symbolKey(";"),
            symbolKey("!"), symbolKey("?"), symbolKey("="), symbolKey("_"),
        ),
        listOf(
            lettersKey,
            commaKey(),
            spaceKey(3.8f),
            periodKey(),
            KeySpec("backspace", "", role = KeyRole.BACKSPACE, weight = 1.4f),
            KeySpec("enter", "", role = KeyRole.ENTER, weight = 1.4f),
        ),
    )

    val GEAR_KEY: KeySpec = KeySpec("gear", "", role = KeyRole.GEAR)

    /** Microphone button in the toolbar. Starts voice typing. */
    val MIC_KEY: KeySpec = KeySpec("mic", "", role = KeyRole.MIC)

    /** The rows to draw for a page. The number row only appears on the letters page. */
    fun rowsFor(page: KeyboardPage, showNumberRow: Boolean): List<List<KeySpec>> = when (page) {
        KeyboardPage.LETTERS ->
            if (showNumberRow) listOf(NUMBER_ROW) + LETTER_ROWS else LETTER_ROWS
        KeyboardPage.SYMBOLS -> SYMBOL_ROWS
    }

    /** Long-press hint for a key, or null when it has none. */
    fun longPressSymbol(key: KeySpec): String? = key.alt

    /** All keys on a page, in drawing order. */
    fun keysFor(page: KeyboardPage, showNumberRow: Boolean): List<KeySpec> =
        rowsFor(page, showNumberRow).flatten()
}
