package com.buffy.keys

import android.content.Context
import com.buffy.keys.core.SwipeDecoder
import com.buffy.keys.core.SwipePoint

/**
 * Loads the offline word list from the APK assets once and keeps it in memory.
 * The list is a plain text file inside the APK: no network, no storage permission.
 * The last decoder is kept too, so a swipe only scores words and does not rebuild
 * the list unless the key height or the key positions change.
 */
object SwipeDictionary {
    const val ASSET_NAME = "dictionary.txt"

    @Volatile
    private var cached: List<String>? = null

    private var cachedDecoder: SwipeDecoder? = null
    private var cachedKeys: Map<Char, SwipePoint>? = null
    private var cachedHeightPx: Float = 0f

    fun words(context: Context): List<String> {
        cached?.let { return it }
        synchronized(this) {
            cached?.let { return it }
            val loaded = runCatching {
                context.applicationContext.assets.open(ASSET_NAME).bufferedReader().use { reader ->
                    SwipeDecoder.parseWordList(reader.readText())
                }
            }.getOrDefault(emptyList())
            cached = loaded
            return loaded
        }
    }

    /** Builds a decoder for the current key positions, or null when the word list is missing. */
    fun decoder(context: Context, keys: Map<Char, SwipePoint>, keyHeightPx: Float): SwipeDecoder? {
        val list = words(context)
        if (list.isEmpty() || keys.isEmpty()) return null
        synchronized(this) {
            val existing = cachedDecoder
            if (existing != null && cachedHeightPx == keyHeightPx && cachedKeys == keys) return existing
            val created = SwipeDecoder(keys, keyHeightPx, list)
            cachedDecoder = created
            cachedKeys = keys
            cachedHeightPx = keyHeightPx
            return created
        }
    }
}
