package com.pinyin.keyboard.engine

import android.content.Context
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.util.zip.GZIPInputStream

/**
 * Offline next-word prediction engine for:
 * - Spanish ("como " -> "estás", "te", "va", "siempre", "puedes"...)
 * - Chinese Pinyin with tones ("nǐ " -> "hǎo", "men", "de", "shì"...)
 * - Chinese Hanzi ("你" -> "好", "们", "的"...; "你好" -> "吗", "呀", "请问"...)
 *
 * Also supports lightweight in-session on-device bigram learning so the keyboard
 * adapts to phrases the user writes frequently.
 */
class NextWordPredictor {

    private val spanishMap = HashMap<String, String>(512)
    private val englishMap = HashMap<String, String>(512)
    private val pinyinMap = HashMap<String, String>(1024)
    private val hanziMap = HashMap<String, String>(26_000, 0.85f)

    // Lightweight learned user bigrams (most recently used first)
    private val learnedSpanish = HashMap<String, ArrayDeque<String>>()
    private val learnedEnglish = HashMap<String, ArrayDeque<String>>()
    private val learnedPinyin = HashMap<String, ArrayDeque<String>>()
    private val learnedHanzi = HashMap<String, ArrayDeque<String>>()

    @Volatile
    var isLoaded: Boolean = false
        private set

    val spanishTriggerCount: Int get() = spanishMap.size
    val englishTriggerCount: Int get() = englishMap.size
    val pinyinTriggerCount: Int get() = pinyinMap.size
    val hanziTriggerCount: Int get() = hanziMap.size

    fun loadFromAssets(context: Context, assetName: String = "next_words.gzbin") {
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
        val localEs = HashMap<String, String>(512)
        val localEn = HashMap<String, String>(512)
        val localPy = HashMap<String, String>(1024)
        val localZh = HashMap<String, String>(26_000, 0.85f)

        reader.forEachLine { rawLine ->
            if (rawLine.length < 5 || rawLine[0] == '#') return@forEachLine
            val t1 = rawLine.indexOf('\t')
            if (t1 <= 0) return@forEachLine
            val t2 = rawLine.indexOf('\t', t1 + 1)
            if (t2 <= t1 + 1) return@forEachLine

            val lang = rawLine.substring(0, t1)
            val trigger = rawLine.substring(t1 + 1, t2)
            val packed = rawLine.substring(t2 + 1).trim()
            if (trigger.isEmpty() || packed.isEmpty()) return@forEachLine

            when (lang) {
                "ES" -> localEs[trigger] = packed
                "EN" -> localEn[trigger] = packed
                "PY" -> localPy[trigger] = packed
                "ZH" -> localZh[trigger] = packed
            }
        }

        synchronized(this) {
            spanishMap.clear()
            spanishMap.putAll(localEs)
            englishMap.clear()
            englishMap.putAll(localEn)
            pinyinMap.clear()
            pinyinMap.putAll(localPy)
            hanziMap.clear()
            hanziMap.putAll(localZh)
            isLoaded = true
        }
    }

    /**
     * Predicts the next Spanish word given the text before the cursor.
     * Supports both "como " (after space) and sentence start.
     */
    fun predictSpanishNext(textBeforeCursor: String, maxResults: Int = 6): List<String> {
        if (!isLoaded) return emptyList()
        val trimmed = textBeforeCursor.trimEnd()
        if (trimmed.isEmpty()) {
            return SPANISH_STARTERS.take(maxResults)
        }

        val lastChar = trimmed.last()
        if (lastChar in ".!?¡¿\n") {
            return SPANISH_STARTERS.take(maxResults)
        }

        val prevWord = extractLastSpanishWord(trimmed)
        if (prevWord.isEmpty()) return emptyList()

        val key = SpanishAutocorrectEngine.foldSpanish(prevWord)
        val results = LinkedHashSet<String>(maxResults * 2)

        synchronized(learnedSpanish) {
            learnedSpanish[key]?.forEach { w ->
                if (results.size < maxResults) results.add(w)
            }
        }
        spanishMap[key]?.let { packed ->
            addPacked(packed, results, maxResults)
        }
        if (results.isEmpty()) {
            SPANISH_FALLBACKS.forEach { w ->
                if (results.size < maxResults) results.add(w)
            }
        }
        return results.toList()
    }

    /**
     * Predicts the next Chinese Pinyin (with tone marks) word given text before the cursor.
     * Works for both "nǐ " and "ni ", or multi-word phrases like "nǐ hǎo ".
     */
    fun predictPinyinNext(textBeforeCursor: String, maxResults: Int = 6): List<String> {
        if (!isLoaded) return emptyList()
        val trimmed = textBeforeCursor.trimEnd()
        if (trimmed.isEmpty()) {
            return PINYIN_STARTERS.take(maxResults)
        }

        val lastChar = trimmed.last()
        if (lastChar in ".!?。！？\n") {
            return PINYIN_STARTERS.take(maxResults)
        }

        val tokens = extractLastPinyinTokens(trimmed, count = 2)
        if (tokens.isEmpty()) return emptyList()

        val results = LinkedHashSet<String>(maxResults * 2)

        // Try 2-word combined key first (e.g. "nǐ hǎo" -> "nihao" -> "ma", "ya"...)
        if (tokens.size >= 2) {
            val combinedKey = PinyinToneEngine.toLookupKey(tokens[0] + tokens[1]).filter { it in 'a'..'z' }
            synchronized(learnedPinyin) {
                learnedPinyin[combinedKey]?.forEach { if (results.size < maxResults) results.add(it) }
            }
            pinyinMap[combinedKey]?.let { addPacked(it, results, maxResults) }
        }

        // Then last single token (e.g. "nǐ" -> "ni" -> "hǎo", "men", "de"...)
        val lastKey = PinyinToneEngine.toLookupKey(tokens.last()).filter { it in 'a'..'z' }
        if (lastKey.isNotEmpty()) {
            synchronized(learnedPinyin) {
                learnedPinyin[lastKey]?.forEach { if (results.size < maxResults) results.add(it) }
            }
            pinyinMap[lastKey]?.let { addPacked(it, results, maxResults) }
        }

        return results.toList()
    }

    /**
     * Predicts the next Chinese Hanzi word/character given text immediately before the cursor.
     * Checks 3-char, 2-char, and 1-char trailing CJK context (longest match prioritized).
     */
    fun predictHanziNext(textBeforeCursor: String, maxResults: Int = 8): List<String> {
        if (!isLoaded) return emptyList()
        val trimmed = textBeforeCursor.trimEnd()
        if (trimmed.isEmpty()) return emptyList()

        // Extract up to 4 trailing CJK characters
        var start = trimmed.length
        while (start > 0 && isCjkChar(trimmed[start - 1]) && trimmed.length - start < 4) {
            start--
        }
        val cjkSuffix = trimmed.substring(start)
        if (cjkSuffix.isEmpty()) return emptyList()

        val results = LinkedHashSet<String>(maxResults * 2)

        // Try longest suffix first (3 -> 2 -> 1 chars, e.g., "对不起", "你好", "你")
        for (len in minOf(3, cjkSuffix.length) downTo 1) {
            if (results.size >= maxResults) break
            val sub = cjkSuffix.substring(cjkSuffix.length - len)
            synchronized(learnedHanzi) {
                learnedHanzi[sub]?.forEach { if (results.size < maxResults) results.add(it) }
            }
            hanziMap[sub]?.let { addPacked(it, results, maxResults) }
        }

        return results.toList()
    }

    /**
     * Predicts the next English word given the text before the cursor.
     */
    fun predictEnglishNext(textBeforeCursor: String, maxResults: Int = 6): List<String> {
        if (!isLoaded) return emptyList()
        val trimmed = textBeforeCursor.trimEnd()
        if (trimmed.isEmpty()) {
            return ENGLISH_STARTERS.take(maxResults)
        }

        val lastChar = trimmed.last()
        if (lastChar in ".!?\n") {
            return ENGLISH_STARTERS.take(maxResults)
        }

        val prevWord = EnglishAutocorrectEngine.extractTrailingEnglishWord(trimmed)
        if (prevWord.isEmpty()) return emptyList()

        val key = prevWord.lowercase()
        val results = LinkedHashSet<String>(maxResults * 2)

        synchronized(learnedEnglish) {
            learnedEnglish[key]?.forEach { w ->
                if (results.size < maxResults) results.add(formatEnglishPrediction(w))
            }
        }
        englishMap[key]?.let { packed ->
            val rawSet = LinkedHashSet<String>(maxResults * 2)
            addPacked(packed, rawSet, maxResults)
            rawSet.forEach { w ->
                if (results.size < maxResults) results.add(formatEnglishPrediction(w))
            }
        }
        if (results.isEmpty()) {
            ENGLISH_FALLBACKS.forEach { w ->
                if (results.size < maxResults) results.add(w)
            }
        }
        return results.toList()
    }

    fun learnEnglishPair(prevWord: String, nextWord: String) {
        val k = prevWord.trim().lowercase()
        val v = nextWord.trim()
        if (k.isEmpty() || v.isEmpty() || k == v.lowercase()) return
        recordLearned(learnedEnglish, k, v)
    }

    private fun formatEnglishPrediction(word: String): String = when (word) {
        "i" -> "I"
        "i'm" -> "I'm"
        "i've" -> "I've"
        "i'll" -> "I'll"
        "i'd" -> "I'd"
        else -> word
    }

    fun learnSpanishPair(prevWord: String, nextWord: String) {
        val k = SpanishAutocorrectEngine.foldSpanish(prevWord.trim())
        val v = nextWord.trim()
        if (k.length < 2 || v.length < 2 || k == SpanishAutocorrectEngine.foldSpanish(v)) return
        recordLearned(learnedSpanish, k, v)
    }

    fun learnPinyinPair(prevWord: String, nextWord: String) {
        val k = PinyinToneEngine.toLookupKey(prevWord.trim()).filter { it in 'a'..'z' }
        val v = nextWord.trim()
        if (k.isEmpty() || v.isEmpty()) return
        recordLearned(learnedPinyin, k, v)
    }

    fun learnHanziPair(prevHanzi: String, nextHanzi: String) {
        val k = prevHanzi.trim()
        val v = nextHanzi.trim()
        if (k.isEmpty() || v.isEmpty() || !k.all { isCjkChar(it) } || !v.all { isCjkChar(it) }) return
        val key = if (k.length > 3) k.takeLast(2) else k
        recordLearned(learnedHanzi, key, v)
    }

    private fun recordLearned(map: HashMap<String, ArrayDeque<String>>, key: String, value: String) {
        synchronized(map) {
            val deque = map.getOrPut(key) { ArrayDeque(4) }
            deque.remove(value)
            deque.addFirst(value)
            while (deque.size > 4) deque.removeLast()
        }
    }

    private fun addPacked(packed: String, out: LinkedHashSet<String>, maxResults: Int) {
        var start = 0
        val len = packed.length
        while (start < len && out.size < maxResults) {
            val sp = packed.indexOf(' ', start)
            val end = if (sp < 0) len else sp
            if (end > start) {
                out.add(packed.substring(start, end))
            }
            start = end + 1
        }
    }

    private fun extractLastSpanishWord(trimmed: String): String {
        var idx = trimmed.length
        while (idx > 0 && SpanishAutocorrectEngine.isSpanishLetter(trimmed[idx - 1])) {
            idx--
        }
        return trimmed.substring(idx)
    }

    private fun extractLastPinyinTokens(trimmed: String, count: Int): List<String> {
        val tokens = ArrayList<String>(count)
        var i = trimmed.length - 1
        while (i >= 0 && tokens.size < count) {
            while (i >= 0 && !PinyinToneEngine.isPinyinLetter(trimmed[i])) {
                if (trimmed[i] in ".!?。！？,\n") return tokens.reversed()
                i--
            }
            if (i < 0) break
            val end = i + 1
            while (i >= 0 && PinyinToneEngine.isPinyinLetter(trimmed[i])) {
                i--
            }
            val start = i + 1
            if (end > start) {
                tokens.add(trimmed.substring(start, end))
            }
        }
        return tokens.reversed()
    }

    companion object {
        private val SPANISH_STARTERS = listOf("Hola", "Buenos", "Gracias", "Cómo", "Qué", "Por")
        private val SPANISH_FALLBACKS = listOf("y", "de", "en", "con", "para", "que")
        private val ENGLISH_STARTERS = listOf("Hi", "Hello", "Thanks", "How", "What", "I")
        private val ENGLISH_FALLBACKS = listOf("and", "the", "to", "in", "of", "for")
        private val PINYIN_STARTERS = listOf("nǐ", "wǒ", "xièxie", "zǎoshang", "qǐngwèn", "hǎo")

        fun isCjkChar(ch: Char): Boolean =
            ch in '\u3400'..'\u4DBF' || ch in '\u4E00'..'\u9FFF'
    }
}
