package com.buffy.keys.core

/** OFF = lower case. SHIFT = one capital next. CAPS = caps lock. */
enum class ShiftState { OFF, SHIFT, CAPS }

object ShiftLogic {
    /** Two Shift taps closer together than this count as a double tap. */
    const val DOUBLE_TAP_MS = 350L

    fun isUpperCase(state: ShiftState): Boolean = state != ShiftState.OFF

    fun letterOutput(letter: String, state: ShiftState): String =
        if (state == ShiftState.OFF) letter.lowercase() else letter.uppercase()

    /**
     * Works out the next Shift state for a burst of taps.
     * [tapCount] is the number of taps in the current burst and [burstStart] is the
     * state before tap 1. One tap toggles Shift; two quick taps from OFF or SHIFT
     * give caps lock; a third tap turns Shift off.
     */
    fun afterShiftTap(current: ShiftState, tapCount: Int, burstStart: ShiftState): ShiftState = when {
        tapCount <= 1 -> if (current == ShiftState.OFF) ShiftState.SHIFT else ShiftState.OFF
        tapCount == 2 -> when (burstStart) {
            ShiftState.OFF -> ShiftState.CAPS
            ShiftState.SHIFT -> ShiftState.CAPS
            ShiftState.CAPS -> ShiftState.SHIFT
        }
        else -> ShiftState.OFF
    }

    /** After a key is typed, one-shot Shift clears; caps lock stays on. */
    fun afterCharacter(current: ShiftState): ShiftState =
        if (current == ShiftState.CAPS) ShiftState.CAPS else ShiftState.OFF

    /**
     * True at the start of a field or after a finished sentence.
     * Text after ".", "!", "?" or a new line counts as a new sentence.
     */
    fun atSentenceStart(beforeCursor: CharSequence?): Boolean {
        val text = beforeCursor?.toString() ?: return true
        val trimmed = text.trimEnd()
        if (trimmed.isEmpty()) return true
        val trailing = text.substring(trimmed.length)
        if (trailing.indexOf('\n') >= 0 || trailing.indexOf('\r') >= 0) return true
        return trimmed.last() in ".!?"
    }
}
