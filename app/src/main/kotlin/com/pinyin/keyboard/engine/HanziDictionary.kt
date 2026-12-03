package com.pinyin.keyboard.engine

import android.content.Context
import java.io.BufferedReader
import java.io.InputStreamReader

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

private data class PhraseEntry(
    val hanzi: String,
    val pinyinDisplay: String,
    val lookupKey: String,
)

/**
 * Offline Pinyin-to-Hanzi lookup engine supporting:
 * - Multi-syllable words & phrases (e.g. "nihao" -> "你好", "zhongguo" -> "中国")
 * - Single-syllable lookup across all standard Mandarin syllables
 * - Tone-filtered lookup (e.g. "ma3" or "mǎ" prioritizes 3rd tone characters like 马, 码)
 * - Prefix suggestions while mid-syllable
 */
class HanziDictionary {

    private val syllableMap = HashMap<String, MutableList<SyllableEntry>>(512)
    private val phraseMap = HashMap<String, MutableList<PhraseEntry>>(512)
    @Volatile
    var isLoaded: Boolean = false
        private set

    fun loadFromAssets(context: Context, assetName: String = "pinyin_dict.tsv") {
        if (isLoaded) return
        context.assets.open(assetName).use { input ->
            loadFromReader(BufferedReader(InputStreamReader(input, Charsets.UTF_8)))
        }
    }

    fun loadFromReader(reader: BufferedReader) {
        val localSyllables = HashMap<String, MutableList<SyllableEntry>>(512)
        val localPhrases = HashMap<String, MutableList<PhraseEntry>>(512)

        reader.forEachLine { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#")) return@forEachLine
            val parts = line.split('\t')
            if (parts.size < 3) return@forEachLine

            val type = parts[0]
            when (type) {
                "S" -> {
                    // Format: S \t baseSyllable \t tone(0..4) \t chars (space-separated or individual chars)
                    val base = parts[1].lowercase().replace('ü', 'v')
                    val tone = parts[2].toIntOrNull() ?: 0
                    val charsStr = parts.getOrNull(3)?.trim() ?: return@forEachLine
                    val pinyinWithTone = PinyinToneEngine.applyToneToSyllable(base, tone) ?: base
                    val list = localSyllables.getOrPut(base) { mutableListOf() }
                    for (ch in charsStr) {
                        if (!ch.isWhitespace()) {
                            list.add(SyllableEntry(ch.toString(), tone, pinyinWithTone))
                        }
                    }
                }
                "P" -> {
                    // Format: P \t lookupKey \t pinyinDisplay \t hanzi1 hanzi2 ...
                    val key = parts[1].lowercase().replace('ü', 'v')
                    val pinyinDisplay = parts[2]
                    val words = parts.getOrNull(3)?.trim()?.split(' ')?.filter { it.isNotEmpty() }
                        ?: return@forEachLine
                    val list = localPhrases.getOrPut(key) { mutableListOf() }
                    for (word in words) {
                        list.add(PhraseEntry(word, pinyinDisplay, key))
                    }
                }
            }
        }

        synchronized(this) {
            syllableMap.clear()
            syllableMap.putAll(localSyllables)
            phraseMap.clear()
            phraseMap.putAll(localPhrases)
            isLoaded = true
        }
    }

    /**
     * Looks up Hanzi candidates for the given composing Pinyin string.
     * Supports toneless pinyin ("nihao"), toned pinyin ("nǐ", "mǎ"), and numeric tones ("ni3", "ma3").
     */
    fun lookup(rawComposing: String, maxResults: Int = 24): List<HanziCandidate> {
        if (rawComposing.isBlank()) return emptyList()

        // Check if input ends with an explicit tone digit 1..5
        val trailingDigit = rawComposing.lastOrNull()?.takeIf { it in '1'..'5' }?.digitToInt()
        val inputWithoutDigit = if (trailingDigit != null) rawComposing.dropLast(1) else rawComposing
        val explicitTone = trailingDigit?.let { if (it == 5) 0 else it }
            ?: PinyinToneEngine.extractToneNumber(inputWithoutDigit).takeIf { it in 1..4 }

        val cleanKey = PinyinToneEngine.toLookupKey(inputWithoutDigit).filter { it in 'a'..'z' }
        if (cleanKey.isEmpty()) return emptyList()

        val results = LinkedHashMap<String, HanziCandidate>()

        fun addCandidate(hanzi: String, pinyinDisplay: String, consumedLen: Int) {
            if (results.size >= maxResults) return
            if (!results.containsKey(hanzi)) {
                results[hanzi] = HanziCandidate(hanzi, pinyinDisplay, consumedLen)
            }
        }

        // 1. Exact phrase matches (consumes full input)
        if (explicitTone == null) {
            phraseMap[cleanKey]?.forEach { entry ->
                addCandidate(entry.hanzi, entry.pinyinDisplay, rawComposing.length)
            }
        }

        // 2. Single syllable exact match (tone-filtered when user specified a tone)
        val exactSyllableEntries = syllableMap[cleanKey]
        if (exactSyllableEntries != null) {
            if (explicitTone != null) {
                exactSyllableEntries
                    .filter { it.tone == explicitTone }
                    .forEach { addCandidate(it.hanzi, it.pinyinWithTone, rawComposing.length) }
            } else {
                exactSyllableEntries.forEach {
                    addCandidate(it.hanzi, it.pinyinWithTone, rawComposing.length)
                }
            }
        }

        // 3. Multi-syllable segmentation: match longest prefix phrase or first syllable so user can commit piece by piece
        val segments = PinyinToneEngine.segmentPinyin(cleanKey)
        if (segments.size >= 2) {
            for (count in segments.size - 1 downTo 2) {
                val subKey = segments.take(count).joinToString("")
                val consumed = consumedLengthForPrefix(rawComposing, subKey.length)
                phraseMap[subKey]?.forEach { entry ->
                    addCandidate(entry.hanzi, entry.pinyinDisplay, consumed)
                }
            }

            val firstSyllable = segments.first()
            val consumedFirst = consumedLengthForPrefix(rawComposing, firstSyllable.length)
            syllableMap[firstSyllable]?.forEach { entry ->
                addCandidate(entry.hanzi, entry.pinyinWithTone, consumedFirst)
            }
        }

        // 4. Prefix phrase matches when typing without explicit tone (e.g., "zhongg" -> "中国")
        if (explicitTone == null && cleanKey.length >= 2) {
            phraseMap.entries
                .asSequence()
                .filter { it.key.startsWith(cleanKey) && it.key != cleanKey }
                .sortedBy { it.key.length }
                .take(6)
                .forEach { (_, entries) ->
                    entries.forEach { entry ->
                        addCandidate(entry.hanzi, entry.pinyinDisplay, rawComposing.length)
                    }
                }
        }

        // 5. Remaining tones for an exact syllable (after explicit-tone matches so user isn't stuck)
        if (exactSyllableEntries != null && explicitTone != null) {
            exactSyllableEntries
                .filter { it.tone != explicitTone }
                .forEach { addCandidate(it.hanzi, it.pinyinWithTone, rawComposing.length) }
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
        // Also consume an immediately trailing tone digit if present
        if (idx < rawComposing.length && rawComposing[idx] in '1'..'5') {
            idx++
        }
        return idx
    }
}
