package com.pinyin.keyboard.engine

/**
 * Pure Pinyin tone placement, normalization, and syllabification engine.
 * Follows standard Hanyu Pinyin rules (ISO 7098):
 * 1. If 'a' or 'e' is present, the tone mark goes on it.
 * 2. If 'ou' is present, the tone mark goes on 'o'.
 * 3. Otherwise, the tone mark goes on the last vowel (e.g., iu -> iū, ui -> uī, uo -> uō).
 * 4. 'v' or 'u:' is normalized to 'ü'.
 */
object PinyinToneEngine {

    private val toneTable: Map<Char, List<Char>> = mapOf(
        'a' to listOf('a', 'ā', 'á', 'ǎ', 'à'),
        'e' to listOf('e', 'ē', 'é', 'ě', 'è'),
        'i' to listOf('i', 'ī', 'í', 'ǐ', 'ì'),
        'o' to listOf('o', 'ō', 'ó', 'ǒ', 'ò'),
        'u' to listOf('u', 'ū', 'ú', 'ǔ', 'ù'),
        'ü' to listOf('ü', 'ǖ', 'ǘ', 'ǚ', 'ǜ'),
        'A' to listOf('A', 'Ā', 'Á', 'Ǎ', 'À'),
        'E' to listOf('E', 'Ē', 'É', 'Ě', 'È'),
        'I' to listOf('I', 'Ī', 'Í', 'Ǐ', 'Ì'),
        'O' to listOf('O', 'Ō', 'Ó', 'Ǒ', 'Ò'),
        'U' to listOf('U', 'Ū', 'Ú', 'Ǔ', 'Ù'),
        'Ü' to listOf('Ü', 'Ǖ', 'Ǘ', 'Ǚ', 'Ǜ'),
    )

    private val tonedToBaseAndTone: Map<Char, Pair<Char, Int>> = buildMap {
        for ((base, forms) in toneTable) {
            for (tone in 1..4) {
                put(forms[tone], base to tone)
            }
        }
    }

    private val vowels = setOf('a', 'e', 'i', 'o', 'u', 'ü', 'A', 'E', 'I', 'O', 'U', 'Ü')

    /** All valid Mandarin Pinyin base syllables (using 'v' for 'ü' where applicable, plus 'ü' equivalents). */
    val validSyllables: Set<String> = setOf(
        "a", "ai", "an", "ang", "ao",
        "ba", "bai", "ban", "bang", "bao", "bei", "ben", "beng", "bi", "bian", "biao", "bie", "bin", "bing", "bo", "bu",
        "ca", "cai", "can", "cang", "cao", "ce", "cen", "ceng", "cha", "chai", "chan", "chang", "chao", "che", "chen", "cheng", "chi", "chong", "chou", "chu", "chua", "chuai", "chuan", "chuang", "chui", "chun", "chuo", "ci", "cong", "cou", "cu", "cuan", "cui", "cun", "cuo",
        "da", "dai", "dan", "dang", "dao", "de", "dei", "den", "deng", "di", "dia", "dian", "diao", "die", "ding", "diu", "dong", "dou", "du", "duan", "dui", "dun", "duo",
        "e", "ei", "en", "eng", "er",
        "fa", "fan", "fang", "fei", "fen", "feng", "fiao", "fo", "fou", "fu",
        "ga", "gai", "gan", "gang", "gao", "ge", "gei", "gen", "geng", "gong", "gou", "gu", "gua", "guai", "guan", "guang", "gui", "gun", "guo",
        "ha", "hai", "han", "hang", "hao", "he", "hei", "hen", "heng", "hm", "hng", "hong", "hou", "hu", "hua", "huai", "huan", "huang", "hui", "hun", "huo",
        "ji", "jia", "jian", "jiang", "jiao", "jie", "jin", "jing", "jiong", "jiu", "ju", "juan", "jue", "jun",
        "ka", "kai", "kan", "kang", "kao", "ke", "kei", "ken", "keng", "kong", "kou", "ku", "kua", "kuai", "kuan", "kuang", "kui", "kun", "kuo",
        "la", "lai", "lan", "lang", "lao", "le", "lei", "leng", "li", "lia", "lian", "liang", "liao", "lie", "lin", "ling", "liu", "lo", "long", "lou", "lu", "luan", "lue", "lun", "luo", "lv", "lve", "lü", "lüe",
        "m", "ma", "mai", "man", "mang", "mao", "me", "mei", "men", "meng", "mi", "mian", "miao", "mie", "min", "ming", "miu", "mo", "mou", "mu",
        "n", "na", "nai", "nan", "nang", "nao", "ne", "nei", "nen", "neng", "ng", "ni", "nian", "niang", "niao", "nie", "nin", "ning", "niu", "nong", "nou", "nu", "nuan", "nue", "nun", "nuo", "nv", "nve", "nü", "nüe",
        "o", "ou",
        "pa", "pai", "pan", "pang", "pao", "pei", "pen", "peng", "pi", "pian", "piao", "pie", "pin", "ping", "po", "pou", "pu",
        "qi", "qia", "qian", "qiang", "qiao", "qie", "qin", "qing", "qiong", "qiu", "qu", "quan", "que", "qun",
        "ran", "rang", "rao", "re", "ren", "reng", "ri", "rong", "rou", "ru", "rua", "ruan", "rui", "run", "ruo",
        "sa", "sai", "san", "sang", "sao", "se", "sen", "seng", "sha", "shai", "shan", "shang", "shao", "she", "shei", "shen", "sheng", "shi", "shou", "shu", "shua", "shuai", "shuan", "shuang", "shui", "shun", "shuo", "si", "song", "sou", "su", "suan", "sui", "sun", "suo",
        "ta", "tai", "tan", "tang", "tao", "te", "tei", "teng", "ti", "tian", "tiao", "tie", "ting", "tong", "tou", "tu", "tuan", "tui", "tun", "tuo",
        "wa", "wai", "wan", "wang", "wei", "wen", "weng", "wo", "wu",
        "xi", "xia", "xian", "xiang", "xiao", "xie", "xin", "xing", "xiong", "xiu", "xu", "xuan", "xue", "xun",
        "ya", "yan", "yang", "yao", "ye", "yi", "yin", "ying", "yo", "yong", "you", "yu", "yuan", "yue", "yun",
        "za", "zai", "zan", "zang", "zao", "ze", "zei", "zen", "zeng", "zha", "zhai", "zhan", "zhang", "zhao", "zhe", "zhei", "zhen", "zheng", "zhi", "zhong", "zhou", "zhu", "zhua", "zhuai", "zhuan", "zhuang", "zhui", "zhun", "zhuo", "zi", "zong", "zou", "zu", "zuan", "zui", "zun", "zuo",
    )

    fun isPinyinLetter(ch: Char): Boolean =
        ch in 'a'..'z' || ch in 'A'..'Z' || ch == 'ü' || ch == 'Ü' || tonedToBaseAndTone.containsKey(ch)

    fun normalizeUmlaut(text: String): String {
        val sb = StringBuilder(text.length)
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            when {
                ch == 'v' -> sb.append('ü')
                ch == 'V' -> sb.append('Ü')
                (ch == 'u' || ch == 'U') && i + 1 < text.length && text[i + 1] == ':' -> {
                    sb.append(if (ch == 'u') 'ü' else 'Ü')
                    i++
                }
                else -> sb.append(ch)
            }
            i++
        }
        return sb.toString()
    }

    /** Strips tone diacritics while preserving 'ü' and letter casing. */
    fun stripTones(text: String): String {
        val sb = StringBuilder(text.length)
        for (ch in text) {
            sb.append(tonedToBaseAndTone[ch]?.first ?: ch)
        }
        return sb.toString()
    }

    /** Converts text to canonical lowercase ASCII lookup key ('ü' -> 'v', tones removed). */
    fun toLookupKey(text: String): String {
        val stripped = stripTones(text).lowercase()
        return stripped.replace('ü', 'v').replace("u:", "v")
    }

    /** Extracts the tone number (1..4) from a syllable if present, otherwise 0. */
    fun extractToneNumber(syllable: String): Int {
        for (ch in syllable) {
            val entry = tonedToBaseAndTone[ch]
            if (entry != null) return entry.second
        }
        return 0
    }

    /** Finds the index of the vowel that receives the tone mark in a normalized, untoned syllable. */
    fun findTargetVowelIndex(normalizedUntoned: String): Int {
        val lower = normalizedUntoned.lowercase()
        val aIdx = lower.indexOf('a')
        if (aIdx >= 0) return aIdx
        val eIdx = lower.indexOf('e')
        if (eIdx >= 0) return eIdx
        val ouIdx = lower.indexOf("ou")
        if (ouIdx >= 0) return ouIdx
        for (i in lower.length - 1 downTo 0) {
            if (lower[i] in vowels) return i
        }
        return -1
    }

    /**
     * Applies tone 1..4 (or 0/5 for neutral tone) to a single Pinyin syllable.
     * Returns the converted syllable, or null if no vowel exists in the syllable.
     */
    fun applyToneToSyllable(syllable: String, tone: Int): String? {
        if (syllable.isEmpty()) return null
        val normalized = stripTones(normalizeUmlaut(syllable))
        val targetIndex = findTargetVowelIndex(normalized)
        if (targetIndex < 0) return null

        if (tone == 0 || tone == 5) {
            return normalized
        }
        if (tone !in 1..4) return null

        val targetChar = normalized[targetIndex]
        val tonedChar = toneTable[targetChar]?.getOrNull(tone) ?: return null
        return buildString(normalized.length) {
            append(normalized, 0, targetIndex)
            append(tonedChar)
            append(normalized, targetIndex + 1, normalized.length)
        }
    }

    /** Returns the 4 tone variants [tone1, tone2, tone3, tone4] for a syllable, or empty if not applicable. */
    fun allToneVariants(syllable: String): List<String> {
        if (syllable.isEmpty()) return emptyList()
        val first = applyToneToSyllable(syllable, 1) ?: return emptyList()
        return listOf(
            first,
            applyToneToSyllable(syllable, 2)!!,
            applyToneToSyllable(syllable, 3)!!,
            applyToneToSyllable(syllable, 4)!!,
        )
    }

    /**
     * Extracts the trailing Pinyin syllable immediately before the cursor.
     * For example:
     * - "ni" -> "ni"
     * - "nǐ" -> "nǐ"
     * - "nihao" -> "hao"
     * - "Hola ni" -> "ni"
     * - "zhuang" -> "zhuang"
     */
    fun extractTrailingSyllable(textBeforeCursor: String): String {
        if (textBeforeCursor.isEmpty()) return ""
        var start = textBeforeCursor.length
        while (start > 0 && isPinyinLetter(textBeforeCursor[start - 1])) {
            start--
        }
        val token = textBeforeCursor.substring(start)
        if (token.isEmpty()) return ""

        // If the entire token is already a valid single syllable or short incomplete syllable, return it.
        val lookup = toLookupKey(token)
        if (lookup in validSyllables) return token

        // If the token contains multiple concatenated syllables (e.g., "nihao"), take the last valid suffix.
        val maxSyllableLen = minOf(6, token.length)
        for (len in maxSyllableLen downTo 1) {
            val suffix = token.substring(token.length - len)
            if (toLookupKey(suffix) in validSyllables) {
                // Ensure the prefix isn't breaking a valid longer onset like 'zh'/'ch'/'sh'
                val prefix = token.substring(0, token.length - len)
                if (prefix.isEmpty() || canEndWithValidSyllable(toLookupKey(prefix))) {
                    return suffix
                }
            }
        }
        // Fallback: return the whole token if short (up to 6 chars), else last 6 chars
        return if (token.length <= 6) token else token.takeLast(6)
    }

    private fun canEndWithValidSyllable(prefixLookup: String): Boolean {
        if (prefixLookup.isEmpty()) return true
        val maxLen = minOf(6, prefixLookup.length)
        for (len in maxLen downTo 1) {
            if (prefixLookup.substring(prefixLookup.length - len) in validSyllables) {
                return true
            }
        }
        return false
    }

    /**
     * Segments a continuous lowercase ASCII pinyin string (e.g., "nihao", "zhongguo", "xibanya")
     * into individual syllables using greedy longest valid match with backtracking.
     */
    fun segmentPinyin(rawInput: String): List<String> {
        val clean = toLookupKey(rawInput).filter { it in 'a'..'z' }
        if (clean.isEmpty()) return emptyList()

        val memo = HashMap<Int, List<String>?>()
        fun solve(idx: Int): List<String>? {
            if (idx == clean.length) return emptyList()
            if (memo.containsKey(idx)) return memo[idx]

            val maxLen = minOf(6, clean.length - idx)
            for (len in maxLen downTo 1) {
                val part = clean.substring(idx, idx + len)
                if (part in validSyllables) {
                    val rest = solve(idx + len)
                    if (rest != null) {
                        val result = listOf(part) + rest
                        memo[idx] = result
                        return result
                    }
                }
            }
            memo[idx] = null
            return null
        }

        val exact = solve(0)
        if (exact != null) return exact

        // Partial input (user is mid-syllable, e.g. "niha" or "zhon"):
        // Consume valid syllables greedily from the left and keep the trailing partial syllable.
        val result = mutableListOf<String>()
        var idx = 0
        while (idx < clean.length) {
            var matched: String? = null
            val maxLen = minOf(6, clean.length - idx)
            for (len in maxLen downTo 1) {
                val part = clean.substring(idx, idx + len)
                if (part in validSyllables) {
                    // Prefer leaving a valid prefix for the next syllable if possible
                    val nextIdx = idx + len
                    if (nextIdx == clean.length || hasSyllableWithPrefix(clean.substring(nextIdx))) {
                        matched = part
                        break
                    }
                }
            }
            if (matched != null) {
                result.add(matched)
                idx += matched.length
            } else {
                result.add(clean.substring(idx))
                break
            }
        }
        return result
    }

    fun hasSyllableWithPrefix(prefix: String): Boolean {
        if (prefix.isEmpty()) return true
        return validSyllables.any { it.startsWith(prefix) || prefix.startsWith(it) }
    }

    /** Long-press accent variants for Pinyin mode. */
    fun pinyinLongPressVariants(key: String, uppercase: Boolean): List<String> {
        val variants = when (key.lowercase()) {
            "a" -> listOf("ā", "á", "ǎ", "à", "a")
            "e" -> listOf("ē", "é", "ě", "è", "e")
            "i" -> listOf("ī", "í", "ǐ", "ì", "i")
            "o" -> listOf("ō", "ó", "ǒ", "ò", "o")
            "u" -> listOf("ū", "ú", "ǔ", "ù", "ü", "ǖ", "ǘ", "ǚ", "ǜ")
            "v" -> listOf("ü", "ǖ", "ǘ", "ǚ", "ǜ", "v")
            else -> emptyList()
        }
        return if (uppercase) variants.map { it.uppercase() } else variants
    }

    /** Long-press accent variants for Spanish mode. */
    fun spanishLongPressVariants(key: String, uppercase: Boolean): List<String> {
        val variants = when (key.lowercase()) {
            "a" -> listOf("á", "à", "ä", "â", "a")
            "e" -> listOf("é", "è", "ë", "ê", "e")
            "i" -> listOf("í", "ì", "ï", "î", "i")
            "o" -> listOf("ó", "ò", "ö", "ô", "o")
            "u" -> listOf("ú", "ü", "ù", "û", "u")
            "n" -> listOf("ñ", "n")
            "?" -> listOf("¿", "?")
            "!" -> listOf("¡", "!")
            "." -> listOf("…", "?", "!", "¿", "¡")
            else -> emptyList()
        }
        return if (uppercase) variants.map { it.uppercase() } else variants
    }
}
