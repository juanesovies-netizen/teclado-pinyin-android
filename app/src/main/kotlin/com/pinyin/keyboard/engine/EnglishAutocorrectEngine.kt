package com.pinyin.keyboard.engine

import android.content.Context
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.util.zip.GZIPInputStream
import kotlin.math.abs
import kotlin.math.ln

data class EnglishSuggestionResult(
    val suggestions: List<String>,
    val autoCorrection: String?,
)

/**
 * High-speed offline English autocorrect & suggestion engine.
 *
 * Features:
 * - Full 120k+ valid English lexicon (Hunspell US English expansion + corpus frequencies + contractions)
 * - Automatic contraction restoration ("dont" -> "don't", "cant" -> "can't", "im" -> "I'm", "youre" -> "you're")
 * - Automatic pronoun "I" capitalization ("i" -> "I", "i'm" -> "I'm", "i've" -> "I've", "i'll" -> "I'll", "i'd" -> "I'd")
 * - SymSpell 1-delete index + Damerau-Levenshtein + QWERTY adjacency scoring for typo & transposition fixes
 * - On-device user-word learning when tapping the verbatim word chip
 */
class EnglishAutocorrectEngine {

    private val validWords = HashMap<String, Int>(140_000, 0.85f)
    private val contractionFoldMap = HashMap<String, MutableList<String>>(2_000)
    private val delete1Index = HashMap<String, MutableList<String>>(260_000, 0.85f)
    private val prefixBuckets = HashMap<String, MutableList<String>>(800)

    @Volatile
    var isLoaded: Boolean = false
        private set

    val wordCount: Int
        get() = validWords.size

    fun loadFromAssets(context: Context, assetName: String = "en_dict.gzbin") {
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
        val localValid = HashMap<String, Int>(140_000, 0.85f)
        val localFold = HashMap<String, MutableList<String>>(2_000)
        val localDelete1 = HashMap<String, MutableList<String>>(260_000, 0.85f)
        val localPrefixes = HashMap<String, MutableList<String>>(800)

        var rank = 0
        reader.forEachLine { rawLine ->
            val tabIdx = rawLine.indexOf('\t')
            if (tabIdx <= 0) return@forEachLine
            val word = rawLine.substring(0, tabIdx)
            val freq = rawLine.substring(tabIdx + 1).toIntOrNull() ?: 1

            localValid[word] = freq
            val folded = foldEnglish(word)

            if (folded != word) {
                val list = localFold.getOrPut(folded) { ArrayList(2) }
                if (list.size < 4 && word !in list) {
                    list.add(word)
                }
            }

            if (rank < SYMSPELL_TOP_WORDS && folded.length in 2..18) {
                for (i in folded.indices) {
                    val del = StringBuilder(folded.length - 1)
                        .append(folded, 0, i)
                        .append(folded, i + 1, folded.length)
                        .toString()
                    val bucket = localDelete1.getOrPut(del) { ArrayList(3) }
                    if (bucket.size < MAX_DELETE_BUCKET && word !in bucket) {
                        bucket.add(word)
                    }
                }
            }

            if (rank < PREFIX_TOP_WORDS && folded.length >= 2) {
                val p2 = folded.substring(0, 2)
                val bucket = localPrefixes.getOrPut(p2) { ArrayList(64) }
                if (bucket.size < 250) {
                    bucket.add(word)
                }
            }

            rank++
        }

        synchronized(this) {
            validWords.clear()
            validWords.putAll(localValid)
            contractionFoldMap.clear()
            contractionFoldMap.putAll(localFold)
            delete1Index.clear()
            delete1Index.putAll(localDelete1)
            prefixBuckets.clear()
            prefixBuckets.putAll(localPrefixes)
            isLoaded = true
        }
    }

    fun isValidWord(word: String): Boolean {
        if (!isLoaded || word.isEmpty()) return true
        return validWords.containsKey(word.lowercase())
    }

    fun learnWord(word: String) {
        val lower = word.trim().lowercase()
        if (lower.length < 2) return
        synchronized(this) {
            validWords[lower] = maxOf(validWords[lower] ?: 0, 50_000)
        }
    }

    fun suggest(rawWord: String, maxSuggestions: Int = 5): EnglishSuggestionResult {
        if (!isLoaded || rawWord.isBlank()) {
            return EnglishSuggestionResult(emptyList(), null)
        }
        val lower = rawWord.lowercase()
        if (!lower.all { isEnglishWordChar(it) }) {
            return EnglishSuggestionResult(emptyList(), null)
        }

        // Special English rule: standalone lowercase "i" -> autocorrect to "I"
        if (rawWord == "i") {
            return EnglishSuggestionResult(
                suggestions = listOf("I", "I'm", "I'll", "I've"),
                autoCorrection = "I",
            )
        }

        val folded = foldEnglish(lower)
        val isExactValid = validWords.containsKey(lower)

        // Special English rule: lowercase "i'm", "i've", "i'll", "i'd" -> capitalize "I"
        if (isExactValid && lower in I_CONTRACTIONS && rawWord[0].isLowerCase()) {
            val capped = formatEnglishWord(rawWord, lower)
            return EnglishSuggestionResult(
                suggestions = listOf(capped),
                autoCorrection = capped,
            )
        }

        if (isExactValid) {
            val suggestions = LinkedHashSet<String>()
            contractionFoldMap[folded]?.forEach { variant ->
                if (variant != lower) {
                    suggestions.add(formatEnglishWord(rawWord, variant))
                }
            }
            if (folded.length >= 2 && suggestions.size < maxSuggestions) {
                val p2 = folded.substring(0, 2)
                prefixBuckets[p2]?.forEach { cand ->
                    if (suggestions.size >= maxSuggestions) return@forEach
                    if (cand != lower && cand.length > lower.length && foldEnglish(cand).startsWith(folded)) {
                        suggestions.add(formatEnglishWord(rawWord, cand))
                    }
                }
            }
            return EnglishSuggestionResult(
                suggestions = suggestions.take(maxSuggestions),
                autoCorrection = null,
            )
        }

        val candidates = HashMap<String, Double>()

        fun consider(cand: String) {
            if (cand == lower || candidates.containsKey(cand)) return
            val freq = validWords[cand] ?: return
            val candFolded = foldEnglish(cand)
            val maxAllowedDist = if (folded.length <= 3) 1 else 2
            val dist = SpanishAutocorrectEngine.damerauLevenshtein(folded, candFolded, maxAllowedDist)
            if (dist > maxAllowedDist) return

            val score = if (dist == 0) {
                1000.0 + ln(freq.toDouble() + 1.0) * 4.0
            } else {
                val freqScore = ln(freq.toDouble() + 1.0) * 3.2
                val distPenalty = dist * 24.0
                val adjBonus = keyboardAdjacencyBonus(folded, candFolded, dist)
                val firstLetterBonus = if (folded.isNotEmpty() && candFolded.isNotEmpty() && folded[0] == candFolded[0]) 3.5 else 0.0
                val lengthDiffPenalty = abs(folded.length - candFolded.length) * 1.5
                100.0 + freqScore + adjBonus + firstLetterBonus - distPenalty - lengthDiffPenalty
            }
            candidates[cand] = score
        }

        // 1. O(1) Contraction restoration ("dont" -> "don't", "im" -> "I'm")
        contractionFoldMap[folded]?.forEach { consider(it) }
        if (validWords.containsKey(folded)) consider(folded)

        // 2. Adjacent transpositions ("teh" -> "the", "becuase" -> "because", "recieve" -> "receive")
        for (i in 0 until folded.length - 1) {
            if (folded[i] != folded[i + 1]) {
                val swapped = StringBuilder(folded.length)
                    .append(folded, 0, i)
                    .append(folded[i + 1])
                    .append(folded[i])
                    .append(folded, i + 2, folded.length)
                    .toString()
                if (validWords.containsKey(swapped)) consider(swapped)
                contractionFoldMap[swapped]?.forEach { consider(it) }
            }
        }

        // 3. SymSpell 1-char missing letter
        delete1Index[folded]?.forEach { consider(it) }

        // 4. 1-char deletions of user input (extra char, substitution, or dist 2)
        if (folded.length >= 2) {
            for (i in folded.indices) {
                val del = StringBuilder(folded.length - 1)
                    .append(folded, 0, i)
                    .append(folded, i + 1, folded.length)
                    .toString()
                if (validWords.containsKey(del)) consider(del)
                contractionFoldMap[del]?.forEach { consider(it) }
                delete1Index[del]?.forEach { consider(it) }
            }
        }

        val rankedCorrections = candidates.entries
            .sortedByDescending { it.value }
            .map { it.key }

        val bestCorrection = rankedCorrections.firstOrNull()?.let { best ->
            val bestDist = SpanishAutocorrectEngine.damerauLevenshtein(folded, foldEnglish(best), 2)
            val bestFreq = validWords[best] ?: 1
            val confident = when {
                bestDist == 0 -> true
                bestDist == 1 && (folded.length >= 3 || bestFreq >= 500) -> true
                bestDist == 2 && folded.length >= 5 && bestFreq >= 200 -> true
                else -> false
            }
            if (confident) formatEnglishWord(rawWord, best) else null
        }

        val suggestions = LinkedHashSet<String>()
        rankedCorrections.take(maxSuggestions).forEach {
            suggestions.add(formatEnglishWord(rawWord, it))
        }

        if (suggestions.size < maxSuggestions && folded.length >= 2) {
            val p2 = folded.substring(0, 2)
            prefixBuckets[p2]?.forEach { cand ->
                if (suggestions.size >= maxSuggestions) return@forEach
                if (foldEnglish(cand).startsWith(folded)) {
                    suggestions.add(formatEnglishWord(rawWord, cand))
                }
            }
        }

        return EnglishSuggestionResult(
            suggestions = suggestions.take(maxSuggestions),
            autoCorrection = bestCorrection,
        )
    }

    private fun formatEnglishWord(original: String, correctedLower: String): String {
        if (correctedLower == "i") return "I"
        if (correctedLower in I_CONTRACTIONS) {
            return if (original.length > 1 && original.all { it.isUpperCase() || it == '\'' }) {
                correctedLower.uppercase()
            } else {
                correctedLower.replaceFirstChar { it.uppercaseChar() }
            }
        }
        if (original.isEmpty()) return correctedLower
        if (original.length > 1 && original.all { it.isUpperCase() || it == '\'' }) {
            return correctedLower.uppercase()
        }
        if (original[0].isUpperCase()) {
            return correctedLower.replaceFirstChar { it.uppercaseChar() }
        }
        return correctedLower
    }

    private fun keyboardAdjacencyBonus(a: String, b: String, dist: Int): Double {
        if (dist != 1 || a.length != b.length) return 0.0
        var diffIdx = -1
        for (i in a.indices) {
            if (a[i] != b[i]) {
                if (diffIdx != -1) return 0.0
                diffIdx = i
            }
        }
        if (diffIdx == -1) return 0.0
        val neighbors = QWERTY_NEIGHBORS[a[diffIdx]] ?: return 0.0
        return if (b[diffIdx] in neighbors) 6.0 else 0.0
    }

    companion object {
        private const val SYMSPELL_TOP_WORDS = 45_000
        private const val PREFIX_TOP_WORDS = 25_000
        private const val MAX_DELETE_BUCKET = 5
        private val I_CONTRACTIONS = setOf("i'm", "i've", "i'll", "i'd")

        private val QWERTY_NEIGHBORS: Map<Char, String> = mapOf(
            'q' to "wa", 'w' to "qesa", 'e' to "wrds", 'r' to "etfd", 't' to "rygf",
            'y' to "tuhg", 'u' to "yijh", 'i' to "uokj", 'o' to "iplk", 'p' to "ol",
            'a' to "qwsz", 's' to "qwedxza", 'd' to "erfcxs", 'f' to "rtgvcd", 'g' to "tyhbvf",
            'h' to "yujnbg", 'j' to "uikmnh", 'k' to "iolmj", 'l' to "opkn",
            'z' to "asx", 'x' to "zsdc", 'c' to "xdfv", 'v' to "cfgb", 'b' to "vghn",
            'n' to "bhjm", 'm' to "njk",
        )

        fun isEnglishWordChar(ch: Char): Boolean {
            val c = ch.lowercaseChar()
            return c in 'a'..'z' || c == '\''
        }

        fun foldEnglish(text: String): String {
            val sb = StringBuilder(text.length)
            for (ch in text.lowercase()) {
                if (ch in 'a'..'z') sb.append(ch)
            }
            return sb.toString()
        }

        fun extractTrailingEnglishWord(textBeforeCursor: String): String {
            if (textBeforeCursor.isEmpty()) return ""
            var start = textBeforeCursor.length
            while (start > 0 && isEnglishWordChar(textBeforeCursor[start - 1])) {
                start--
            }
            val token = textBeforeCursor.substring(start).trim('\'')
            return token
        }
    }
}
