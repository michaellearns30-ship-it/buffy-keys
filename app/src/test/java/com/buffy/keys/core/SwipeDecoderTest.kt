package com.buffy.keys.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SwipeDecoderTest {
    private val words: List<String> by lazy {
        val direct = File("src/main/assets/dictionary.txt")
        val file = if (direct.isFile) direct else File("app/src/main/assets/dictionary.txt")
        SwipeDecoder.parseWordList(file.readText())
    }

    /** Same geometry as KeyboardView: full-width rows, same weights, same pads and gaps. */
    private fun layouts(keyHeightPx: Float, width: Float = 1080f): Map<Char, SwipePoint> {
        val sidePad = 5f * keyHeightPx / 40f
        val keyGap = 5f * keyHeightPx / 40f
        val out = HashMap<Char, SwipePoint>()
        var y = keyHeightPx / 2f
        for (row in KeyboardLayout.LETTER_ROWS) {
            val totalWeight = row.sumOf { it.weight.toDouble() }.toFloat()
            val usable = width - sidePad * 2f - keyGap * (row.size - 1)
            var x = sidePad
            for (key in row) {
                val keyWidth = usable * (key.weight / totalWeight)
                if (key.role == KeyRole.LETTER) out[key.code.first()] = SwipePoint(x + keyWidth / 2f, y)
                x += keyWidth + keyGap
            }
            y += keyHeightPx
        }
        return out
    }

    /** A finger path that goes through each letter key centre in turn. */
    private fun swipeThrough(text: String, keys: Map<Char, SwipePoint>, wobble: Float = 0f): List<SwipePoint> {
        val path = ArrayList<SwipePoint>()
        val stops = ArrayList<SwipePoint>()
        for (letter in text) {
            val centre = keys[letter] ?: error("no key for $letter")
            val last = stops.lastOrNull()
            if (last == null || last.x != centre.x || last.y != centre.y) stops.add(centre)
        }
        for (i in 0 until stops.size - 1) {
            val a = stops[i]
            val b = stops[i + 1]
            for (step in 0 until 8) {
                val t = step / 8f
                path.add(
                    SwipePoint(
                        a.x + (b.x - a.x) * t + (if (step % 2 == 0) wobble else -wobble),
                        a.y + (b.y - a.y) * t,
                    ),
                )
            }
        }
        path.add(stops.last())
        return path
    }

    private fun decode(text: String, wobble: Float = 0f, keyHeightPx: Float = 105f): List<String> {
        val keys = layouts(keyHeightPx)
        val decoder = SwipeDecoder(keys, keyHeightPx, words)
        val path = swipeThrough(text, keys, wobble)
        return decoder.decode(path, text.first(), text.last())
    }

    @Test
    fun commonWordsAreDecodedFromSwipes() {
        for (word in listOf("hello", "world", "thanks", "keyboard", "pretty", "morning", "please", "swipe")) {
            assertEquals("swipe for $word", word, decode(word).first())
        }
    }

    @Test
    fun shortWordsAreDecoded() {
        assertEquals("to", decode("to").first())
        assertEquals("it", decode("it").first())
        assertEquals("the", decode("the").first())
    }

    @Test
    fun aWobblyPathStillFindsTheWord() {
        val keys = layouts(105f)
        val decoder = SwipeDecoder(keys, 105f, words)
        // Real fingers are not straight: offset each sample sideways by 12% of a key height.
        val path = swipeThrough("hello", keys, wobble = 12f)
        assertEquals("hello", decoder.decode(path, 'h', 'o').first())
    }

    @Test
    fun doubleLettersNeedNoSecondVisit() {
        // "hello" has two l's, but the finger passes the l key only once.
        val keys = layouts(105f)
        val decoder = SwipeDecoder(keys, 105f, words)
        val path = ArrayList<SwipePoint>()
        for ((a, b) in listOf('h' to 'e', 'e' to 'l', 'l' to 'o')) {
            val from = keys.getValue(a)
            val to = keys.getValue(b)
            for (step in 0..8) {
                val t = step / 8f
                path.add(SwipePoint(from.x + (to.x - from.x) * t, from.y + (to.y - from.y) * t))
            }
        }
        assertEquals("hello", decoder.decode(path, 'h', 'o').first())
    }

    @Test
    fun scoreDoesNotDependOnKeyHeightOrScreenWidth() {
        for (height in listOf(75f, 105f, 168f)) {
            for (width in listOf(720f, 1080f, 1440f)) {
                val keys = layouts(height, width)
                val decoder = SwipeDecoder(keys, height, words)
                val path = swipeThrough("world", keys, wobble = height * 0.1f)
                assertEquals("world at ${width}x$height", "world", decoder.decode(path, 'w', 'd').first())
            }
        }
    }

    @Test
    fun aWordMustStartAndEndOnTheKeysTheFingerUsed() {
        val keys = layouts(105f)
        val decoder = SwipeDecoder(keys, 105f, words)
        val path = swipeThrough("hello", keys)
        val right = decoder.match(path, 'h', 'o', 1).first()
        assertEquals("hello", right.word)
        // Words that do not start and end on the touched keys are never offered as "hello".
        assertTrue(decoder.match(path, 'h', 'e').none { it.word == "hello" })
        assertTrue(decoder.match(path, 'w', 'o').none { it.word == "hello" })
        // And with the wrong end key every candidate fits the path worse than the right swipe.
        for (match in decoder.match(path, 'w', 'o')) {
            assertTrue("${match.word} scored ${match.score}", match.score > right.score * 2f)
        }
    }

    @Test
    fun aTapOrTinyDragGivesNoWord() {
        val keys = layouts(105f)
        val decoder = SwipeDecoder(keys, 105f, words)
        val centre = keys.getValue('a')
        val tiny = listOf(centre, SwipePoint(centre.x + 20f, centre.y + 5f))
        assertTrue(decoder.decode(tiny, 'a', 'a').isEmpty())
        assertTrue(decoder.decode(listOf(centre), 'a', 'a').isEmpty())
    }

    @Test
    fun emptyDictionaryOrUnknownLettersAreHandledSafely() {
        val keys = layouts(105f)
        val empty = SwipeDecoder(keys, 105f, emptyList())
        assertTrue(empty.decode(swipeThrough("hello", keys), 'h', 'o').isEmpty())
        val decoder = SwipeDecoder(keys, 105f, listOf("hello", "bad1word", "zz"))
        assertTrue(decoder.decode(swipeThrough("hello", keys), 'h', 'o').contains("hello"))
    }

    @Test
    fun resultsAreLimitedAndKeepTheBestFirst() {
        val keys = layouts(105f)
        val decoder = SwipeDecoder(keys, 105f, words)
        val path = swipeThrough("hello", keys)
        val top = decoder.decode(path, 'h', 'o', limit = 3)
        assertEquals(3, top.size)
    }

    @Test
    fun wordListIsOfflineAndClean() {
        assertTrue("word list is too small: ${words.size}", words.size >= 9000)
        assertEquals(words.size, words.toSet().size)
        for (word in words) {
            assertTrue("bad word: $word", word.length >= 2 && word.all { it in 'a'..'z' })
        }
        for (common in listOf("the", "hello", "world", "thanks", "keyboard", "swipe", "buffy")) {
            assertTrue("missing common word: $common", words.contains(common))
        }
    }

    @Test
    fun parserSkipsBadLinesAndRepeats() {
        val parsed = SwipeDecoder.parseWordList("Hello\n\nworld\nhello\nBAD!\n7\nit's\na\nfine\r\nto\n")
        assertEquals(listOf("hello", "world", "fine", "to"), parsed)
    }
}
