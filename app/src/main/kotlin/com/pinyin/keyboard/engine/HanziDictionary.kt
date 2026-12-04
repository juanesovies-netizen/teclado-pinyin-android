package com.pinyin.keyboard.engine

import android.content.Context
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.util.zip.GZIPInputStream

data class HanziCandidate(
    val hanzi: String,
    val pinyinDisplay: String,
    val consumedInputLength: Int,
)

private data class SyllableEntry(
    val hanzi: String,
    val tone: Int,
    val pinyinWithTone: String,
)

/**
 * High-speed, low-memory offline Pinyin-to-Hanzi lookup engine supporting:
 * - 26,700+ single CJK characters with tone-tagged readings (30,000+ syllable+tone pairs)
 * - 228,000+ frequency-ranked Simplified Chinese words, idioms (成语), and phrases
 * - Tone-filtered lookup (e.g. "ma3" or "mǎ" prioritizes 3rd tone characters like 马, 码)
 * - Fast prefix bucket indexing for sub-millisecond prefix suggestions
 * - Multi-syllable partial consumption (e.g. typing "nihaoma" and picking "你好" leaves "ma")
 */
class HanziDictionary {

    /** Toneless ASCII syllable (e.g. "ma", "lv") -> frequency-ordered character readings. */
    private val syllableMap = HashMap<String, MutableList<SyllableEntry>>(512)

    /** Concatenated pinyin key (e.g. "nihao") -> space-separated frequency-ordered phrases ("你好 您好"). */
    private val phraseMap = HashMap<String, String>(180_000, 0.85f)

    /** Prefix buckets (first 2-3 letters) -> top high-frequency phrase keys for O(1) prefix lookups. */
    private val phrasePrefixBuckets = HashMap<String, MutableList<String>>(4_096)

    @Volatile
    var isLoaded: Boolean = false
        private set

    val phraseKeyCount: Int
        get() = phraseMap.size

    val singleSyllableCount: Int
        get() = syllableMap.size

    fun loadFromAssets(context: Context, assetName: String = "pinyin_dict.gzbin") {
        if (isLoaded) return
        context.assets.open(assetName).use { raw ->
            loadFromStream(raw, isGzip = assetName.endsWith(".gz") || assetName.endsWith(".gzbin"))
        }
    }

    fun loadFromStream(stream: InputStream, isGzip: Boolean) {
        val input = if (isGzip) GZIPInputStream(stream) else stream
        BufferedReader(InputStreamReader(input, Charsets.UTF_8)).use { reader ->
            loadFromReader(reader)
        }
    }

    fun loadFromReader(reader: BufferedReader) {
        val localSyllables = HashMap<String, MutableList<SyllableEntry>>(512)
        val localPhrases = HashMap<String, String>(180_000, 0.85f)
        val localPrefixBuckets = HashMap<String, MutableList<String>>(4_096)
        var phraseRank = 0

        reader.forEachLine { rawLine ->
            if (rawLine.isEmpty() || rawLine[0] == '#') return@forEachLine
            val type = rawLine[0]
            if (rawLine.length < 4 || rawLine[1] != '\t') return@forEachLine

            when (type) {
                'S' -> {
                    // Format: S \t baseSyllable \t tone(0..4) \t charsInFreqOrder
                    val t2 = rawLine.indexOf('\t', 2)
                    if (t2 < 0) return@forEachLine
                    val t3 = rawLine.indexOf('\t', t2 + 1)
                    if (t3 < 0) return@forEachLine

                    val base = rawLine.substring(2, t2).lowercase().replace('ü', 'v')
                    val tone = rawLine.substring(t2 + 1, t3).toIntOrNull() ?: 0
                    val charsStr = rawLine.substring(t3 + 1)
                    val pinyinWithTone = PinyinToneEngine.applyToneToSyllable(base, tone) ?: base
                    val list = localSyllables.getOrPut(base) { ArrayList(32) }
                    for (ch in charsStr) {
                        if (!ch.isWhitespace()) {
                            list.add(SyllableEntry(ch.toString(), tone, pinyinWithTone))
                        }
                    }
                }
                'P' -> {
                    // Supports both compact 3-column format (P \t key \t word1 word2)
                    // and legacy 4-column format (P \t key \t display \t word1 word2)
                    val t2 = rawLine.indexOf('\t', 2)
                    if (t2 < 0) return@forEachLine
                    val key = rawLine.substring(2, t2).lowercase().replace('ü', 'v')
                    val t3 = rawLine.indexOf('\t', t2 + 1)
                    val wordsPacked = if (t3 >= 0) rawLine.substring(t3 + 1).trim() else rawLine.substring(t2 + 1).trim()
                    if (key.isEmpty() || wordsPacked.isEmpty()) return@forEachLine

                    val existing = localPhrases[key]
                    if (existing == null) {
                        localPhrases[key] = wordsPacked
                    } else {
                        localPhrases[key] = "$existing $wordsPacked"
                    }

                    // Index top 45,000 most frequent phrase keys by 2- and 3-char prefix for instant prefix completion
                    if (phraseRank < PREFIX_INDEX_LIMIT && key.length >= 2) {
                        val p2 = key.substring(0, 2)
                        val b2 = localPrefixBuckets.getOrPut(p2) { ArrayList(32) }
                        if (b2.size < MAX_PREFIX_BUCKET) b2.add(key)
                        if (key.length >= 3) {
                            val p3 = key.substring(0, 3)
                            val b3 = localPrefixBuckets.getOrPut(p3) { ArrayList(32) }
                            if (b3.size < MAX_PREFIX_BUCKET) b3.add(key)
                        }
                    }
                    phraseRank++
                }
            }
        }

        synchronized(this) {
            syllableMap.clear()
            syllableMap.putAll(localSyllables)
            phraseMap.clear()
            phraseMap.putAll(localPhrases)
            phrasePrefixBuckets.clear()
            phrasePrefixBuckets.putAll(localPrefixBuckets)
            isLoaded = true
        }
    }

    /**
     * Looks up Hanzi candidates for the given composing Pinyin string.
     * Supports toneless pinyin ("nihao"), toned pinyin ("nǐ", "mǎ"), and numeric tones ("ni3", "ma3").
     */
    fun lookup(rawComposing: String, maxResults: Int = 28): List<HanziCandidate> {
        if (rawComposing.isBlank() || !isLoaded) return emptyList()

        // Check if input ends with an explicit tone digit 1..5
        val trailingDigit = rawComposing.lastOrNull()?.takeIf { it in '1'..'5' }?.digitToInt()
        val inputWithoutDigit = if (trailingDigit != null) rawComposing.dropLast(1) else rawComposing
        val explicitTone = trailingDigit?.let { if (it == 5) 0 else it }
            ?: PinyinToneEngine.extractToneNumber(inputWithoutDigit).takeIf { it in 1..4 }

        val cleanKey = PinyinToneEngine.toLookupKey(inputWithoutDigit).filter { it in 'a'..'z' }
        if (cleanKey.isEmpty()) return emptyList()

        val results = LinkedHashMap<String, HanziCandidate>(maxResults * 2)

        fun addCandidate(hanzi: String, pinyinDisplay: String, consumedLen: Int) {
            if (results.size >= maxResults) return
            if (!results.containsKey(hanzi)) {
                results[hanzi] = HanziCandidate(hanzi, pinyinDisplay, consumedLen)
            }
        }

        fun addPackedPhrases(packed: String, displayKey: String, consumedLen: Int, limit: Int = maxResults) {
            var added = 0
            var start = 0
            val len = packed.length
            while (start < len && added < limit && results.size < maxResults) {
                val space = packed.indexOf(' ', start)
                val end = if (space < 0) len else space
                if (end > start) {
                    val word = packed.substring(start, end)
                    addCandidate(word, displayKey, consumedLen)
                    added++
                }
                start = end + 1
            }
        }

        // 1. Exact phrase matches (consumes full input)
        if (explicitTone == null) {
            phraseMap[cleanKey]?.let { packed ->
                addPackedPhrases(packed, cleanKey, rawComposing.length)
            }
        }

        // 2. Single syllable exact match (tone-filtered when user specified a tone)
        val exactSyllableEntries = syllableMap[cleanKey]
        if (exactSyllableEntries != null) {
            if (explicitTone != null) {
                for (entry in exactSyllableEntries) {
                    if (results.size >= maxResults) break
                    if (entry.tone == explicitTone) {
                        addCandidate(entry.hanzi, entry.pinyinWithTone, rawComposing.length)
                    }
                }
            } else {
                // Prioritize common characters across tones cleanly (already frequency-ordered per tone,
                // take top 2 from each tone first so common tones 1/2/3/4/0 all surface, then the rest)
                val byTone = Array<MutableList<SyllableEntry>>(5) { ArrayList() }
                for (entry in exactSyllableEntries) {
                    val t = entry.tone.coerceIn(0, 4)
                    byTone[t].add(entry)
                }
                for (tier in 0 until 3) {
                    for (t in intArrayOf(0, 1, 2, 3, 4)) {
                        byTone[t].getOrNull(tier)?.let { entry ->
                            addCandidate(entry.hanzi, entry.pinyinWithTone, rawComposing.length)
                        }
                    }
                }
                for (entry in exactSyllableEntries) {
                    if (results.size >= maxResults) break
                    addCandidate(entry.hanzi, entry.pinyinWithTone, rawComposing.length)
                }
            }
        }

        // 3. Multi-syllable segmentation: match longest prefix phrase or first syllable so user can commit piece by piece
        val segments = PinyinToneEngine.segmentPinyin(cleanKey)
        if (segments.size >= 2) {
            for (count in segments.size - 1 downTo 2) {
                if (results.size >= maxResults) break
                val subKey = segments.take(count).joinToString("")
                val consumed = consumedLengthForPrefix(rawComposing, subKey.length)
                phraseMap[subKey]?.let { packed ->
                    addPackedPhrases(packed, subKey, consumed, limit = 6)
                }
            }

            if (results.size < maxResults) {
                val firstSyllable = segments.first()
                val consumedFirst = consumedLengthForPrefix(rawComposing, firstSyllable.length)
                syllableMap[firstSyllable]?.forEach { entry ->
                    if (results.size >= maxResults) return@forEach
                    addCandidate(entry.hanzi, entry.pinyinWithTone, consumedFirst)
                }
            }
        }

        // 4. Fast prefix phrase matches when typing without explicit tone (e.g., "zhongg" -> "中国")
        if (explicitTone == null && cleanKey.length >= 2 && results.size < maxResults) {
            val bucketKey = if (cleanKey.length >= 3) cleanKey.substring(0, 3) else cleanKey.substring(0, 2)
            val bucket = phrasePrefixBuckets[bucketKey]
            if (bucket != null) {
                var matchedKeys = 0
                for (candKey in bucket) {
                    if (results.size >= maxResults || matchedKeys >= 6) break
                    if (candKey.length > cleanKey.length && candKey.startsWith(cleanKey)) {
                        phraseMap[candKey]?.let { packed ->
                            addPackedPhrases(packed, candKey, rawComposing.length, limit = 2)
                            matchedKeys++
                        }
                    }
                }
            }
        }

        // 5. Remaining tones for an exact syllable (after explicit-tone matches so user isn't stuck)
        if (exactSyllableEntries != null && explicitTone != null && results.size < maxResults) {
            for (entry in exactSyllableEntries) {
                if (results.size >= maxResults) break
                if (entry.tone != explicitTone) {
                    addCandidate(entry.hanzi, entry.pinyinWithTone, rawComposing.length)
                }
            }
        }

        // 6. Prefix match on single syllables if still few results (e.g. typing "zh" -> 中 这 只 知...)
        if (results.size < maxResults && exactSyllableEntries == null && segments.size <= 1) {
            syllableMap.entries
                .asSequence()
                .filter { it.key.startsWith(cleanKey) }
                .sortedBy { it.key.length }
                .take(8)
                .forEach { (_, entries) ->
                    entries.take(4).forEach { entry ->
                        addCandidate(entry.hanzi, entry.pinyinWithTone, rawComposing.length)
                    }
                }
        }

        return results.values.toList()
    }

    /** Maps a number of consumed ASCII letters back to the character count in the original raw composing string. */
    private fun consumedLengthForPrefix(rawComposing: String, consumedLetters: Int): Int {
        var letters = 0
        var idx = 0
        while (idx < rawComposing.length && letters < consumedLetters) {
            if (PinyinToneEngine.isPinyinLetter(rawComposing[idx])) {
                letters++
            }
            idx++
        }
        if (idx < rawComposing.length && rawComposing[idx] in '1'..'5') {
            idx++
        }
        return idx
    }

    companion object {
        private const val PREFIX_INDEX_LIMIT = 45_000
        private const val MAX_PREFIX_BUCKET = 120
    }
}
