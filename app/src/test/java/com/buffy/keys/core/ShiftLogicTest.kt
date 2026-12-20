package com.buffy.keys.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShiftLogicTest {
    @Test
    fun letterCaseFollowsShiftState() {
        assertEquals("a", ShiftLogic.letterOutput("a", ShiftState.OFF))
        assertEquals("A", ShiftLogic.letterOutput("a", ShiftState.SHIFT))
        assertEquals("A", ShiftLogic.letterOutput("a", ShiftState.CAPS))
        assertFalse(ShiftLogic.isUpperCase(ShiftState.OFF))
        assertTrue(ShiftLogic.isUpperCase(ShiftState.SHIFT))
        assertTrue(ShiftLogic.isUpperCase(ShiftState.CAPS))
    }

    @Test
    fun singleShiftToTurnsShiftOn() {
        assertEquals(ShiftState.OFF, ShiftState.OFF)
        val next = ShiftLogic.afterShiftTap(ShiftState.OFF, tapCount = 1, burstStart = ShiftState.OFF)
        assertEquals(ShiftState.SHIFT, next)
    }

    @Test
    fun doubleTapShiftFromOffGivesCapsLock() {
        val first = ShiftLogic.afterShiftTap(ShiftState.OFF, tapCount = 1, burstStart = ShiftState.OFF)
        assertEquals(ShiftState.SHIFT, first)
        val second = ShiftLogic.afterShiftTap(first, tapCount = 2, burstStart = ShiftState.OFF)
        assertEquals(ShiftState.CAPS, second)
        val third = ShiftLogic.afterShiftTap(second, tapCount = 3, burstStart = ShiftState.OFF)
        assertEquals(ShiftState.OFF, third)
    }

    @Test
    fun doubleTapShiftWhileAutoShiftIsOnAlsoGivesCapsLock() {
        // A field starts with auto-shift on.
        val first = ShiftLogic.afterShiftTap(ShiftState.SHIFT, tapCount = 1, burstStart = ShiftState.SHIFT)
        assertEquals(ShiftState.OFF, first)
        val second = ShiftLogic.afterShiftTap(first, tapCount = 2, burstStart = ShiftState.SHIFT)
        assertEquals(ShiftState.CAPS, second)
    }

    @Test
    fun singleTapOnCapsLockTurnsItOff() {
        assertEquals(
            ShiftState.OFF,
            ShiftLogic.afterShiftTap(ShiftState.CAPS, tapCount = 1, burstStart = ShiftState.CAPS),
        )
        assertEquals(
            ShiftState.SHIFT,
            ShiftLogic.afterShiftTap(ShiftState.OFF, tapCount = 2, burstStart = ShiftState.CAPS),
        )
    }

    @Test
    fun capsLockSurvivesTypingButOneShotShiftDoesNot() {
        assertEquals(ShiftState.CAPS, ShiftLogic.afterCharacter(ShiftState.CAPS))
        assertEquals(ShiftState.OFF, ShiftLogic.afterCharacter(ShiftState.SHIFT))
        assertEquals(ShiftState.OFF, ShiftLogic.afterCharacter(ShiftState.OFF))
    }

    @Test
    fun sentenceStartIsDetectedAtTheStartAndAfterEndPunctuation() {
        assertTrue(ShiftLogic.atSentenceStart(null))
        assertTrue(ShiftLogic.atSentenceStart(""))
        assertTrue(ShiftLogic.atSentenceStart("   "))
        assertTrue(ShiftLogic.atSentenceStart("Hello."))
        assertTrue(ShiftLogic.atSentenceStart("Hello. "))
        assertTrue(ShiftLogic.atSentenceStart("Hello! "))
        assertTrue(ShiftLogic.atSentenceStart("Hello? "))
        assertTrue(ShiftLogic.atSentenceStart("Line one\n"))
        assertTrue(ShiftLogic.atSentenceStart("Line one\n  "))
    }

    @Test
    fun sentenceStartIsNotDetectedInTheMiddleOfText() {
        assertFalse(ShiftLogic.atSentenceStart("H"))
        assertFalse(ShiftLogic.atSentenceStart("Hello"))
        assertFalse(ShiftLogic.atSentenceStart("Hello "))
        assertFalse(ShiftLogic.atSentenceStart("Hello. World"))
        assertFalse(ShiftLogic.atSentenceStart("3.14 "))
        assertFalse(ShiftLogic.atSentenceStart("mike@example.com"))
    }
}
