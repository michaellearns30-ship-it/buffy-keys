package com.buffy.keys.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyboardLayoutTest {
    @Test
    fun letterRowsStartWithQwerty() {
        assertEquals("qwertyuiop", KeyboardLayout.LETTER_ROWS[0].joinToString("") { it.code })
        assertEquals("asdfghjkl", KeyboardLayout.LETTER_ROWS[1].joinToString("") { it.code })
        assertEquals("zxcvbnm", KeyboardLayout.LETTER_ROWS[2].filter { it.role == KeyRole.LETTER }.joinToString("") { it.code })
    }

    @Test
    fun lettersPageHasFourRowsAndNumberRowIsOptional() {
        assertEquals(4, KeyboardLayout.rowsFor(KeyboardPage.LETTERS, showNumberRow = false).size)
        assertEquals(26, KeyboardLayout.keysFor(KeyboardPage.LETTERS, showNumberRow = false).count { it.role == KeyRole.LETTER })
        val withNumbers = KeyboardLayout.rowsFor(KeyboardPage.LETTERS, showNumberRow = true)
        assertEquals(5, withNumbers.size)
        assertEquals("1234567890", withNumbers[0].joinToString("") { it.code })
        assertEquals("qwertyuiop", withNumbers[1].joinToString("") { it.code })
        // The default setting keeps the top number row off.
        assertTrue(!KeyboardSettings().showNumberRow)
    }

    @Test
    fun lettersPageHasShiftBackspaceSpaceEnterAndSymbolsKey() {
        val keys = KeyboardLayout.keysFor(KeyboardPage.LETTERS, showNumberRow = false)
        assertEquals(1, keys.count { it.role == KeyRole.SHIFT })
        assertEquals(1, keys.count { it.role == KeyRole.BACKSPACE })
        assertEquals(1, keys.count { it.role == KeyRole.SPACE })
        assertEquals(1, keys.count { it.role == KeyRole.ENTER })
        val symbols = keys.single { it.role == KeyRole.SYMBOLS }
        assertEquals("?123", symbols.label)
        val space = keys.single { it.role == KeyRole.SPACE }
        assertEquals(" ", space.code)
        val bottom = KeyboardLayout.LETTER_ROWS.last()
        assertEquals(KeyRole.SYMBOLS, bottom.first().role)
        assertEquals(KeyRole.ENTER, bottom.last().role)
        assertTrue(bottom.any { it.code == "," })
        assertTrue(bottom.any { it.code == "." })
    }

    @Test
    fun theToolbarHasAMicrophoneKeyAndAGearKey() {
        assertEquals(KeyRole.MIC, KeyboardLayout.MIC_KEY.role)
        assertEquals(KeyRole.GEAR, KeyboardLayout.GEAR_KEY.role)
        assertEquals("mic", KeyboardLayout.MIC_KEY.id)
        assertEquals("gear", KeyboardLayout.GEAR_KEY.id)
        // Neither toolbar button types text on its own.
        assertEquals("", KeyboardLayout.MIC_KEY.code)
        assertEquals("", KeyboardLayout.GEAR_KEY.code)
        // The mic button is a toolbar button, not part of the typed rows.
        val keys = KeyboardLayout.keysFor(KeyboardPage.LETTERS, showNumberRow = false)
        assertEquals(0, keys.count { it.role == KeyRole.MIC })
    }

    @Test
    fun everyLetterHasALongPressSymbol() {
        val letters = KeyboardLayout.keysFor(KeyboardPage.LETTERS, showNumberRow = false)
            .filter { it.role == KeyRole.LETTER }
        assertEquals(26, letters.size)
        for (letter in letters) {
            val alt = KeyboardLayout.longPressSymbol(letter)
            assertNotNull("Missing long-press symbol for ${letter.code}", alt)
            assertEquals(1, alt!!.length)
        }
        val byCode = letters.associateBy { it.code }
        assertEquals("1", byCode.getValue("q").alt)
        assertEquals("0", byCode.getValue("p").alt)
        assertEquals("@", byCode.getValue("a").alt)
        assertEquals(")", byCode.getValue("l").alt)
        assertEquals("*", byCode.getValue("z").alt)
        assertEquals("?", byCode.getValue("m").alt)
    }

    @Test
    fun symbolsPageHasNumbersCommonSymbolsAndControls() {
        assertEquals(4, KeyboardLayout.rowsFor(KeyboardPage.SYMBOLS, showNumberRow = false).size)
        val keys = KeyboardLayout.keysFor(KeyboardPage.SYMBOLS, showNumberRow = false)
        val codes = keys.map { it.code }
        val firstRow = KeyboardLayout.SYMBOL_ROWS[0]
        assertEquals("1234567890", firstRow.joinToString("") { it.code })
        for (symbol in listOf("@", "#", "$", "%", "&", "-", "+", "(", ")", "/", "*", "!", "?", ":", ";", "'", "\"")) {
            assertTrue("Missing symbol $symbol", codes.contains(symbol))
        }
        val switchBack = keys.single { it.role == KeyRole.SYMBOLS }
        assertEquals("ABC", switchBack.label)
        assertEquals(1, keys.count { it.role == KeyRole.BACKSPACE })
        assertEquals(1, keys.count { it.role == KeyRole.ENTER })
        assertEquals(1, keys.count { it.role == KeyRole.SPACE })
    }

    @Test
    fun numberRowKeysHaveSymbolAlternates() {
        assertEquals("1234567890", KeyboardLayout.NUMBER_ROW.joinToString("") { it.code })
        assertEquals("!", KeyboardLayout.NUMBER_ROW.first().alt)
        assertEquals(")", KeyboardLayout.NUMBER_ROW.last().alt)
        assertTrue(KeyboardLayout.NUMBER_ROW.all { it.role == KeyRole.NUMBER })
    }

    @Test
    fun keyIdsAreUniqueOnEachPage() {
        for (page in KeyboardPage.values()) {
            for (showNumbers in listOf(false, true)) {
                val ids = KeyboardLayout.keysFor(page, showNumbers).map { it.id }
                assertEquals("Duplicate key id on $page (numbers=$showNumbers)", ids.size, ids.distinct().size)
            }
        }
    }

    @Test
    fun gearIsItsOwnKey() {
        assertEquals(KeyRole.GEAR, KeyboardLayout.GEAR_KEY.role)
        assertEquals("gear", KeyboardLayout.GEAR_KEY.id)
    }
}
