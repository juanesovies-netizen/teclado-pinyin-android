package com.pinyin.keyboard.engine

import android.content.Context
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.util.zip.GZIPInputStream
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.min

data class SpanishSuggestionResult(
    val suggestions: List<String>,
    val autoCorrection: String?,
)

/**
 * High-speed, low-memory offline Spanish autocorrect & suggestion engine.
 *
 * Features:
 * - Full 655k+ valid Spanish lexicon (all conjugations, plurals, gender forms, accents, ñ)
 * - O(1) instant accent / ñ restoration (e.g. "tambien" -> "también", "manana" -> "mañana", "espanol" -> "español")
 * - SymSpell 1-delete index over the top frequency vocabulary for fast typo/transposition/missing-letter correction
 * - Preserves input capitalization ("Espanol" -> "Español", "ESPANOL" -> "ESPAÑOL")
 * - Never corrupts valid Spanish words (e.g. "esta" stays "esta" on Space, while offering "está" in suggestions)
 */
class SpanishAutocorrectEngine {

    /** All valid lowercase Spanish words -> corpus frequency (1 for valid rare words). */
    private val validWords = HashMap<String, Int>(700_000, 0.85f)

    /** Accent/ñ-folded form -> list of valid accented/ñ forms sorted by descending frequency. */
    private val accentFoldMap = HashMap<String, MutableList<String>>(160_000, 0.85f)

    /** SymSpell 1-char deletion index over top-frequency folded words -> top candidate words. */
    private val delete1Index = HashMap<String, MutableList<String>>(280_000, 0.85f)

    /** Prefix buckets (first 2 folded letters) -> top frequent words for fast prefix suggestions. */
    private val prefixBuckets = HashMap<String, MutableList<String>>(800)

    @Volatile
    var isLoaded: Boolean = false
        private set

    val wordCount: Int
        get() = validWords.size

    fun loadFromAssets(context: Context, assetName: String = "es_dict.gzbin") {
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
        val localValid = HashMap<String, Int>(700_000, 0.85f)
        val localFold = HashMap<String, MutableList<String>>(160_000, 0.85f)
        val localDelete1 = HashMap<String, MutableList<String>>(280_000, 0.85f)
        val localPrefixes = HashMap<String, MutableList<String>>(800)

        var rank = 0
        reader.forEachLine { rawLine ->
            val tabIdx = rawLine.indexOf('\t')
            if (tabIdx <= 0) return@forEachLine
            val word = rawLine.substring(0, tabIdx)
            val freq = rawLine.substring(tabIdx + 1).toIntOrNull() ?: 1

            localValid[word] = freq
            val folded = foldSpanish(word)

            // Index accent/ñ variants (input is already sorted descending by frequency!)
            if (folded != word) {
                val list = localFold.getOrPut(folded) { ArrayList(2) }
                if (list.size < 4 && word !in list) {
                    list.add(word)
                }
            }

            // Build SymSpell 1-delete index on top 45,000 highest-frequency words
            if (rank < SYMSPELL_TOP_WORDS && folded.length in 2..18) {
                // Index the word itself under its folded key if needed for 1-insert lookups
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

            // Build prefix suggestions bucket on top 25,000 words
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
            accentFoldMap.clear()
            accentFoldMap.putAll(localFold)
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

    /**
     * Computes suggestions and the automatic correction (applied on Space) for the word currently being typed.
     */
    fun suggest(rawWord: String, maxSuggestions: Int = 5): SpanishSuggestionResult {
        if (!isLoaded || rawWord.isBlank()) {
            return SpanishSuggestionResult(emptyList(), null)
        }
        val lower = rawWord.lowercase()
        if (!lower.all { isSpanishLetter(it) }) {
            return SpanishSuggestionResult(emptyList(), null)
        }

        val folded = foldSpanish(lower)
        val isExactValid = validWords.containsKey(lower)

        // 1. If the exact word IS valid Spanish:
        // Do NOT force-autocorrect on Space (except well-known overwhelmingly preferred cases? No — never corrupt valid words!),
        // but DO offer accent/ñ variants and prefix completions in the top bar for 1-tap selection.
        if (isExactValid) {
            val suggestions = LinkedHashSet<String>()
            // Offer accented/ñ siblings first (e.g. "esta" -> "está", "mas" -> "más", "ano" -> "año", "hablo" -> "habló")
            accentFoldMap[folded]?.forEach { variant ->
                if (variant != lower) {
                    suggestions.add(applyCasing(rawWord, variant))
                }
            }
            // Offer prefix completions if word length >= 2
            if (folded.length >= 2 && suggestions.size < maxSuggestions) {
                val p2 = folded.substring(0, 2)
                prefixBuckets[p2]?.forEach { cand ->
                    if (suggestions.size >= maxSuggestions) return@forEach
                    if (cand != lower && cand.length > lower.length && foldSpanish(cand).startsWith(folded)) {
                        suggestions.add(applyCasing(rawWord, cand))
                    }
                }
            }
            return SpanishSuggestionResult(
                suggestions = suggestions.take(maxSuggestions),
                autoCorrection = null,
            )
        }

        // 2. Word is NOT in valid Spanish dictionary -> find best autocorrection!
        val candidates = HashMap<String, Double>() // lowercase candidate -> score (higher is better)

        fun consider(cand: String) {
            if (cand == lower || candidates.containsKey(cand)) return
            val freq = validWords[cand] ?: return
            val candFolded = foldSpanish(cand)
            val maxAllowedDist = if (lower.length <= 3) 1 else 2
            val dist = damerauLevenshtein(folded, candFolded, maxAllowedDist)
            if (dist > maxAllowedDist) return

            // Exact accent/ñ-only restoration gets massive priority!
            val score = if (dist == 0) {
                1000.0 + ln(freq.toDouble() + 1.0) * 4.0
            } else {
                val freqScore = ln(freq.toDouble() + 1.0) * 3.2
                val distPenalty = dist * 24.0
                val adjBonus = keyboardAdjacencyBonus(folded, candFolded, dist)
                val firstLetterBonus = if (folded.first() == candFolded.first()) 3.5 else 0.0
                val lengthDiffPenalty = abs(folded.length - candFolded.length) * 1.5
                100.0 + freqScore + adjBonus + firstLetterBonus - distPenalty - lengthDiffPenalty
            }
            candidates[cand] = score
        }

        // 2a. O(1) Accent / ñ restoration (dist == 0 on folded string!)
        accentFoldMap[folded]?.forEach { consider(it) }
        if (validWords.containsKey(folded)) {
            // User accidentally typed a wrong accent mark (e.g. "cása" -> "casa")
            consider(folded)
        }

        // 2b. Adjacent transpositions (e.g. "hloa" -> "hola", "porqeu" -> "porque", "trabjao" -> "trabajo")
        for (i in 0 until folded.length - 1) {
            if (folded[i] != folded[i + 1]) {
                val swapped = StringBuilder(folded.length)
                    .append(folded, 0, i)
                    .append(folded[i + 1])
                    .append(folded[i])
                    .append(folded, i + 2, folded.length)
                    .toString()
                if (validWords.containsKey(swapped)) consider(swapped)
                accentFoldMap[swapped]?.forEach { consider(it) }
            }
        }

        // 2c. SymSpell lookup: user missed 1 char (e.g. "hla" -> "hola", "españl" -> "español")
        delete1Index[folded]?.forEach { consider(it) }

        // 2d. 1-char deletions of user input:
        // - Direct hit in validWords / accentFoldMap = user typed 1 extra char (e.g. "holaa" -> "hola", "tehclado" -> "teclado")
        // - Hit in delete1Index = substitution or edit distance 2 (e.g. "tambiwn" -> "también", "caxa" -> "casa")
        if (folded.length >= 2) {
            for (i in folded.indices) {
                val del = StringBuilder(folded.length - 1)
                    .append(folded, 0, i)
                    .append(folded, i + 1, folded.length)
                    .toString()
                if (validWords.containsKey(del)) consider(del)
                accentFoldMap[del]?.forEach { consider(it) }
                delete1Index[del]?.forEach { consider(it) }
            }
        }

        // 2e. Also check prefix completions to show in suggestion strip (not as autoCorrection unless close)
        val rankedCorrections = candidates.entries
            .sortedByDescending { it.value }
            .map { it.key }

        val bestCorrection = rankedCorrections.firstOrNull()?.let { best ->
            val bestDist = damerauLevenshtein(folded, foldSpanish(best), 2)
            val bestFreq = validWords[best] ?: 1
            // Apply autocorrect on space when:
            // - Accent/ñ-only restoration (dist == 0), OR
            // - Edit distance 1 with reasonable frequency, OR
            // - Edit distance 2 for words of length >= 5 with strong frequency
            val confident = when {
                bestDist == 0 -> true
                bestDist == 1 && (lower.length >= 3 || bestFreq >= 500) -> true
                bestDist == 2 && lower.length >= 5 && bestFreq >= 200 -> true
                else -> false
            }
            if (confident) applyCasing(rawWord, best) else null
        }

        val suggestions = LinkedHashSet<String>()
        rankedCorrections.take(maxSuggestions).forEach {
            suggestions.add(applyCasing(rawWord, it))
        }

        // Fill remaining suggestion slots with prefix completions if helpful
        if (suggestions.size < maxSuggestions && folded.length >= 2) {
            val p2 = folded.substring(0, 2)
            prefixBuckets[p2]?.forEach { cand ->
                if (suggestions.size >= maxSuggestions) return@forEach
                if (foldSpanish(cand).startsWith(folded)) {
                    suggestions.add(applyCasing(rawWord, cand))
                }
            }
        }

        return SpanishSuggestionResult(
            suggestions = suggestions.take(maxSuggestions),
            autoCorrection = bestCorrection,
        )
    }

    private fun applyCasing(original: String, correctedLower: String): String {
        if (original.isEmpty()) return correctedLower
        if (original.length > 1 && original.all { it.isUpperCase() }) {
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

        private val QWERTY_NEIGHBORS: Map<Char, String> = mapOf(
            'q' to "wa", 'w' to "qesa", 'e' to "wrds", 'r' to "etfd", 't' to "rygf",
            'y' to "tuhg", 'u' to "yijh", 'i' to "uokj", 'o' to "iplk", 'p' to "ol",
            'a' to "qwsz", 's' to "qwedxza", 'd' to "erfcxs", 'f' to "rtgvcd", 'g' to "tyhbvf",
            'h' to "yujnbg", 'j' to "uikmnh", 'k' to "iolmj", 'l' to "opkn",
            'z' to "asx", 'x' to "zsdc", 'c' to "xdfv", 'v' to "cfgb", 'b' to "vghn",
            'n' to "bhjm", 'm' to "njk",
        )

        fun isSpanishLetter(ch: Char): Boolean {
            val c = ch.lowercaseChar()
            return c in 'a'..'z' || c in "áéíóúüñ"
        }

        fun foldSpanish(text: String): String {
            val sb = StringBuilder(text.length)
            for (ch in text.lowercase()) {
                sb.append(
                    when (ch) {
                        'á', 'à', 'ä', 'â' -> 'a'
                        'é', 'è', 'ë', 'ê' -> 'e'
                        'í', 'ì', 'ï', 'î' -> 'i'
                        'ó', 'ò', 'ö', 'ô' -> 'o'
                        'ú', 'ù', 'ü', 'û' -> 'u'
                        'ñ' -> 'n'
                        else -> ch
                    }
                )
            }
            return sb.toString()
        }

        /** Optimal String Alignment (restricted Damerau-Levenshtein) with early cutoff. */
        fun damerauLevenshtein(a: String, b: String, maxDist: Int): Int {
            val lenA = a.length
            val lenB = b.length
            if (abs(lenA - lenB) > maxDist) return maxDist + 1
            if (a == b) return 0

            val dp = Array(lenA + 1) { IntArray(lenB + 1) }
            for (i in 0..lenA) dp[i][0] = i
            for (j in 0..lenB) dp[0][j] = j

            for (i in 1..lenA) {
                var rowMin = Int.MAX_VALUE
                for (j in 1..lenB) {
                    val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                    var value = min(
                        min(dp[i - 1][j] + 1, dp[i][j - 1] + 1),
                        dp[i - 1][j - 1] + cost,
                    )
                    if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                        value = min(value, dp[i - 2][j - 2] + 1)
                    }
                    dp[i][j] = value
                    if (value < rowMin) rowMin = value
                }
                if (rowMin > maxDist) return maxDist + 1
            }
            return dp[lenA][lenB]
        }

        fun extractTrailingSpanishWord(textBeforeCursor: String): String {
            if (textBeforeCursor.isEmpty()) return ""
            var start = textBeforeCursor.length
            while (start > 0 && isSpanishLetter(textBeforeCursor[start - 1])) {
                start--
            }
            return textBeforeCursor.substring(start)
        }
    }
}
