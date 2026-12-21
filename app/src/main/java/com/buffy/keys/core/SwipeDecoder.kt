package com.buffy.keys.core

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.sqrt

/** A point on the keyboard in pixels, as reported by the touch screen. */
data class SwipePoint(val x: Float, val y: Float)

/**
 * Turns a swipe across the letter keys into a word, using only the word list
 * that ships in the APK. Pure Kotlin so it can be unit tested.
 *
 * A word is a candidate when it starts with the key where the finger touched
 * down and ends with the key where the finger lifted. Candidates are ranked by:
 *  - how far the word's letter keys are from the finger path (lower is better),
 *  - how far the finger path strays from the straight route through the word's letters,
 *  - how much the path length differs from the route through the word's letters,
 *  - how common the word is in the list (earlier lines are more common).
 *
 * All distances are measured in key heights, so the score does not depend on
 * the screen size or the chosen key height.
 */
class SwipeDecoder(keyCentres: Map<Char, SwipePoint>, keyHeightPx: Float, words: List<String>) {
    private class Entry(
        val word: String,
        val centres: List<SwipePoint>,
        val route: List<SwipePoint>,
        val routeLength: Float,
        val prior: Float,
    )

    private val unit: Float = if (keyHeightPx > 0f) keyHeightPx else 1f
    private val keys: Map<Char, SwipePoint> =
        keyCentres.mapValues { (_, point) -> SwipePoint(point.x / unit, point.y / unit) }

    private val entries: List<Entry> = buildList {
        words.forEachIndexed { index, raw ->
            val word = raw.trim().lowercase()
            if (word.length < 2 || word.length > 24) return@forEachIndexed
            val centres = word.map { letter -> keys[letter] ?: return@forEachIndexed }
            var route = 0f
            for (i in 1 until centres.size) route += distance(centres[i - 1], centres[i])
            val stops = ArrayList<SwipePoint>(centres.size)
            for (centre in centres) {
                val last = stops.lastOrNull()
                if (last == null || last.x != centre.x || last.y != centre.y) stops.add(centre)
            }
            add(Entry(word, centres, stops, route, PRIOR_WEIGHT * ln((index + 1).toDouble()).toFloat()))
        }
    }

    /**
     * Entries grouped by first and last letter. A swipe can only match a word
     * with the same start and end letter, so the search looks only at that group.
     */
    private val byEnds: Map<Int, List<Entry>> = entries.groupBy { endsKey(it.word.first(), it.word.last()) }

    private fun endsKey(first: Char, last: Char): Int = (first.code shl 16) or last.code

    /** One candidate word and its score. A lower score is a better match. */
    data class Match(val word: String, val score: Float)

    /** Returns up to [limit] words, best first. Empty when nothing fits the swipe. */
    fun decode(path: List<SwipePoint>, start: Char, end: Char, limit: Int = 5): List<String> =
        match(path, start, end, limit).map { it.word }

    /** Same as [decode], with the score of each word. */
    fun match(path: List<SwipePoint>, start: Char, end: Char, limit: Int = 5): List<Match> {
        if (entries.isEmpty() || path.size < 2 || limit <= 0) return emptyList()
        val first = start.lowercaseChar()
        val last = end.lowercaseChar()
        val points = resample(path.map { SwipePoint(it.x / unit, it.y / unit) })
        if (points.size < 2) return emptyList()
        var pathLength = 0f
        for (i in 1 until points.size) pathLength += distance(points[i - 1], points[i])
        if (pathLength < MIN_PATH_UNITS) return emptyList()

        val candidates = byEnds[endsKey(first, last)] ?: return emptyList()
        val scored = ArrayList<Match>()
        for (entry in candidates) {
            // Distance from each letter key of the word to the nearest point on the finger path.
            var fromPath = 0f
            for (centre in entry.centres) {
                val d = distanceToPath(centre, points)
                fromPath += d * d
            }
            fromPath /= entry.centres.size

            // Distance from each point of the finger path to the straight route through the word's letters.
            var routeError = 0f
            for (point in points) {
                val d = distanceToPath(point, entry.route)
                routeError += d * d
            }
            routeError /= points.size

            val lengthMismatch = abs(pathLength - entry.routeLength) / max(entry.routeLength, 1f)
            val score = fromPath + COVER_WEIGHT * routeError + LENGTH_WEIGHT * lengthMismatch + entry.prior
            scored.add(Match(entry.word, score))
        }
        scored.sortBy { it.score }
        return scored.take(limit)
    }

    /** Keeps at most [MAX_POINTS] points, spread evenly along the path. */
    private fun resample(points: List<SwipePoint>): List<SwipePoint> {
        val cleaned = ArrayList<SwipePoint>(points.size)
        for (point in points) {
            val last = cleaned.lastOrNull()
            if (last == null || last.x != point.x || last.y != point.y) cleaned.add(point)
        }
        if (cleaned.size <= MAX_POINTS) return cleaned
        val out = ArrayList<SwipePoint>(MAX_POINTS)
        for (i in 0 until MAX_POINTS) {
            val index = (i * (cleaned.size - 1) / (MAX_POINTS - 1)).coerceIn(0, cleaned.size - 1)
            out.add(cleaned[index])
        }
        return out
    }

    private fun distanceToPath(point: SwipePoint, path: List<SwipePoint>): Float {
        if (path.isEmpty()) return Float.MAX_VALUE
        if (path.size == 1) return distance(point, path[0])
        var best = Float.MAX_VALUE
        for (i in 1 until path.size) {
            val d2 = distanceToSegmentSquared(point, path[i - 1], path[i])
            if (d2 < best) best = d2
        }
        return sqrt(best)
    }

    private fun distanceToSegmentSquared(p: SwipePoint, a: SwipePoint, b: SwipePoint): Float {
        val abx = b.x - a.x
        val aby = b.y - a.y
        val lengthSquared = abx * abx + aby * aby
        if (lengthSquared <= 0f) {
            val dx = p.x - a.x
            val dy = p.y - a.y
            return dx * dx + dy * dy
        }
        val t = (((p.x - a.x) * abx + (p.y - a.y) * aby) / lengthSquared).coerceIn(0f, 1f)
        val cx = a.x + abx * t
        val cy = a.y + aby * t
        val dx = p.x - cx
        val dy = p.y - cy
        return dx * dx + dy * dy
    }

    private fun distance(a: SwipePoint, b: SwipePoint): Float {
        val dx = a.x - b.x
        val dy = a.y - b.y
        return sqrt(dx * dx + dy * dy)
    }

    companion object {
        /** A finger must travel at least this many key heights for a word to be picked. */
        const val MIN_PATH_UNITS = 0.8f

        private const val PRIOR_WEIGHT = 0.025f
        private const val COVER_WEIGHT = 0.5f
        private const val LENGTH_WEIGHT = 0.10f
        private const val MAX_POINTS = 48

        /**
         * Reads a one-word-per-line list. Keeps lower-case words of two or more
         * letters from a to z, in file order, with no repeats.
         */
        fun parseWordList(text: String): List<String> {
            val seen = HashSet<String>()
            val out = ArrayList<String>()
            for (line in text.lineSequence()) {
                val word = line.trim().lowercase()
                if (word.length < 2) continue
                if (!word.all { it in 'a'..'z' }) continue
                if (seen.add(word)) out.add(word)
            }
            return out
        }
    }
}
