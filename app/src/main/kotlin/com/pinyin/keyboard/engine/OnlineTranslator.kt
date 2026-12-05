package com.pinyin.keyboard.engine

import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class TranslationLanguage(
    val code: String,
    val displayName: String,
    val shortName: String,
    val pinned: Boolean = false,
)

data class TranslationResult(
    val translatedText: String,
    val romanization: String? = null,
    val detectedSourceCode: String? = null,
)

object TranslationLanguages {
    val AUTO = TranslationLanguage("auto", "Detectar idioma", "Auto", pinned = true)

    val PINNED_TARGETS: List<TranslationLanguage> = listOf(
        TranslationLanguage("es", "Español", "ES", pinned = true),
        TranslationLanguage("zh-CN", "Chino (simplificado)", "中文", pinned = true),
        TranslationLanguage("en", "Inglés", "EN", pinned = true),
        TranslationLanguage("zh-TW", "Chino (tradicional)", "繁體", pinned = true),
    )

    val OTHER_LANGUAGES: List<TranslationLanguage> = listOf(
        TranslationLanguage("af", "Afrikáans", "AF"),
        TranslationLanguage("sq", "Albanés", "SQ"),
        TranslationLanguage("de", "Alemán", "DE"),
        TranslationLanguage("am", "Amhárico", "AM"),
        TranslationLanguage("ar", "Árabe", "AR"),
        TranslationLanguage("hy", "Armenio", "HY"),
        TranslationLanguage("az", "Azerbaiyano", "AZ"),
        TranslationLanguage("bn", "Bengalí", "BN"),
        TranslationLanguage("be", "Bielorruso", "BE"),
        TranslationLanguage("my", "Birmano", "MY"),
        TranslationLanguage("bs", "Bosnio", "BS"),
        TranslationLanguage("bg", "Búlgaro", "BG"),
        TranslationLanguage("km", "Camboyano (Jemer)", "KM"),
        TranslationLanguage("kn", "Canarés", "KN"),
        TranslationLanguage("ca", "Catalán", "CA"),
        TranslationLanguage("ceb", "Cebuano", "CEB"),
        TranslationLanguage("cs", "Checo", "CS"),
        TranslationLanguage("ko", "Coreano", "KO"),
        TranslationLanguage("co", "Corso", "CO"),
        TranslationLanguage("ht", "Criollo haitiano", "HT"),
        TranslationLanguage("hr", "Croata", "HR"),
        TranslationLanguage("da", "Danés", "DA"),
        TranslationLanguage("sk", "Eslovaco", "SK"),
        TranslationLanguage("sl", "Esloveno", "SL"),
        TranslationLanguage("eo", "Esperanto", "EO"),
        TranslationLanguage("et", "Estonio", "ET"),
        TranslationLanguage("eu", "Euskera", "EU"),
        TranslationLanguage("fi", "Finlandés", "FI"),
        TranslationLanguage("fr", "Francés", "FR"),
        TranslationLanguage("fy", "Frisón", "FY"),
        TranslationLanguage("gd", "Gaélico escocés", "GD"),
        TranslationLanguage("cy", "Galés", "CY"),
        TranslationLanguage("gl", "Gallego", "GL"),
        TranslationLanguage("ka", "Georgiano", "KA"),
        TranslationLanguage("el", "Griego", "EL"),
        TranslationLanguage("gu", "Guyaratí", "GU"),
        TranslationLanguage("ha", "Hausa", "HA"),
        TranslationLanguage("haw", "Hawaiano", "HAW"),
        TranslationLanguage("iw", "Hebreo", "HE"),
        TranslationLanguage("hi", "Hindi", "HI"),
        TranslationLanguage("hmn", "Hmong", "HMN"),
        TranslationLanguage("hu", "Húngaro", "HU"),
        TranslationLanguage("ig", "Igbo", "IG"),
        TranslationLanguage("id", "Indonesio", "ID"),
        TranslationLanguage("ga", "Irlandés", "GA"),
        TranslationLanguage("is", "Islandés", "IS"),
        TranslationLanguage("it", "Italiano", "IT"),
        TranslationLanguage("ja", "Japonés", "JA"),
        TranslationLanguage("jw", "Javanés", "JV"),
        TranslationLanguage("kk", "Kazajo", "KK"),
        TranslationLanguage("ky", "Kirguís", "KY"),
        TranslationLanguage("ku", "Kurdo", "KU"),
        TranslationLanguage("lo", "Lao", "LO"),
        TranslationLanguage("la", "Latín", "LA"),
        TranslationLanguage("lv", "Letón", "LV"),
        TranslationLanguage("lt", "Lituano", "LT"),
        TranslationLanguage("lb", "Luxemburgués", "LB"),
        TranslationLanguage("mk", "Macedonio", "MK"),
        TranslationLanguage("ml", "Malayalam", "ML"),
        TranslationLanguage("ms", "Malayo", "MS"),
        TranslationLanguage("mg", "Malgache", "MG"),
        TranslationLanguage("mt", "Maltés", "MT"),
        TranslationLanguage("mi", "Maorí", "MI"),
        TranslationLanguage("mr", "Maratí", "MR"),
        TranslationLanguage("mn", "Mongol", "MN"),
        TranslationLanguage("ne", "Nepalí", "NE"),
        TranslationLanguage("nl", "Neerlandés", "NL"),
        TranslationLanguage("no", "Noruego", "NO"),
        TranslationLanguage("ny", "Nyanja", "NY"),
        TranslationLanguage("or", "Odia", "OR"),
        TranslationLanguage("pa", "Panyabí", "PA"),
        TranslationLanguage("ps", "Pastún", "PS"),
        TranslationLanguage("fa", "Persa", "FA"),
        TranslationLanguage("pl", "Polaco", "PL"),
        TranslationLanguage("pt", "Portugués", "PT"),
        TranslationLanguage("ro", "Rumano", "RO"),
        TranslationLanguage("ru", "Ruso", "RU"),
        TranslationLanguage("sm", "Samoano", "SM"),
        TranslationLanguage("sr", "Serbio", "SR"),
        TranslationLanguage("st", "Sesotho", "ST"),
        TranslationLanguage("sn", "Shona", "SN"),
        TranslationLanguage("sd", "Sindhi", "SD"),
        TranslationLanguage("so", "Somalí", "SO"),
        TranslationLanguage("sw", "Suajili", "SW"),
        TranslationLanguage("sv", "Sueco", "SV"),
        TranslationLanguage("su", "Sundanés", "SU"),
        TranslationLanguage("tl", "Tagalo", "TL"),
        TranslationLanguage("th", "Tailandés", "TH"),
        TranslationLanguage("ta", "Tamil", "TA"),
        TranslationLanguage("tt", "Tártaro", "TT"),
        TranslationLanguage("tg", "Tayiko", "TG"),
        TranslationLanguage("te", "Telugu", "TE"),
        TranslationLanguage("tr", "Turco", "TR"),
        TranslationLanguage("tk", "Turcomano", "TK"),
        TranslationLanguage("uk", "Ucraniano", "UK"),
        TranslationLanguage("ug", "Uigur", "UG"),
        TranslationLanguage("ur", "Urdu", "UR"),
        TranslationLanguage("uz", "Uzbeko", "UZ"),
        TranslationLanguage("vi", "Vietnamita", "VI"),
        TranslationLanguage("xh", "Xhosa", "XH"),
        TranslationLanguage("yi", "Yidis", "YI"),
        TranslationLanguage("yo", "Yoruba", "YO"),
        TranslationLanguage("zu", "Zulú", "ZU"),
    )

    val ALL_TARGETS: List<TranslationLanguage> = PINNED_TARGETS + OTHER_LANGUAGES
    val ALL_SOURCES: List<TranslationLanguage> = listOf(AUTO) + ALL_TARGETS

    private val byCode: Map<String, TranslationLanguage> =
        ALL_SOURCES.associateBy { it.code.lowercase() }

    fun findByCode(code: String?): TranslationLanguage {
        if (code.isNullOrBlank()) return AUTO
        val lower = code.lowercase()
        byCode[lower]?.let { return it }
        if (lower == "zh") return PINNED_TARGETS[1]
        if (lower == "he") return byCode["iw"] ?: AUTO
        return TranslationLanguage(code, code.uppercase(), code.uppercase().take(3))
    }

    fun isChineseCode(code: String): Boolean =
        code.equals("zh-CN", ignoreCase = true) ||
            code.equals("zh-TW", ignoreCase = true) ||
            code.equals("zh", ignoreCase = true)

    fun search(query: String, includeAuto: Boolean): List<TranslationLanguage> {
        val base = if (includeAuto) ALL_SOURCES else ALL_TARGETS
        val needle = foldForSearch(query)
        if (needle.isEmpty()) return base
        return base.filter { lang ->
            foldForSearch(lang.displayName).contains(needle) ||
                lang.code.lowercase().contains(needle) ||
                lang.shortName.lowercase().contains(needle)
        }
    }

    private fun foldForSearch(s: String): String {
        val sb = StringBuilder(s.length)
        for (ch in s.trim().lowercase()) {
            sb.append(
                when (ch) {
                    'á' -> 'a'
                    'é' -> 'e'
                    'í' -> 'i'
                    'ó' -> 'o'
                    'ú', 'ü' -> 'u'
                    'ñ' -> 'n'
                    else -> ch
                }
            )
        }
        return sb.toString()
    }
}

/**
 * Lightweight zero-dependency online translator supporting 100+ languages,
 * auto-detection, Pinyin/romanization output (via dt=rm), and automatic fallback.
 */
class OnlineTranslator {

    private val cache = object : LinkedHashMap<String, TranslationResult>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, TranslationResult>?): Boolean =
            size > 64
    }

    /**
     * Translates [text] from [sourceLang] (e.g. "auto", "es", "en", "zh-CN") to [targetLang].
     * Blocking network call — always invoke on Dispatchers.IO.
     */
    fun translate(text: String, sourceLang: String, targetLang: String): TranslationResult {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return TranslationResult("")

        val cacheKey = "$sourceLang|$targetLang|$trimmed"
        synchronized(cache) {
            cache[cacheKey]?.let { return it }
        }

        val result = runCatching { translateClients5Single(trimmed, sourceLang, targetLang) }
            .recoverCatching { translateGoogleGtx(trimmed, sourceLang, targetLang) }
            .recoverCatching { translateClients5T(trimmed, sourceLang, targetLang) }
            .recoverCatching { translateMyMemory(trimmed, sourceLang, targetLang) }
            .getOrThrow()

        synchronized(cache) {
            cache[cacheKey] = result
        }
        return result
    }

    private fun translateClients5Single(text: String, sourceLang: String, targetLang: String): TranslationResult {
        val encoded = URLEncoder.encode(text, "UTF-8")
        val urlStr =
            "https://clients5.google.com/translate_a/single?client=dict-chrome-ex&sl=$sourceLang&tl=$targetLang&dt=t&dt=rm&q=$encoded"
        val body = httpGet(urlStr)
        return parseGoogleGtxResponse(body)
    }

    private fun translateGoogleGtx(text: String, sourceLang: String, targetLang: String): TranslationResult {
        val encoded = URLEncoder.encode(text, "UTF-8")
        val urlStr =
            "https://translate.googleapis.com/translate_a/single?client=gtx&sl=$sourceLang&tl=$targetLang&dt=t&dt=rm&q=$encoded"
        val body = httpGet(urlStr)
        return parseGoogleGtxResponse(body)
    }

    private fun translateClients5T(text: String, sourceLang: String, targetLang: String): TranslationResult {
        val encoded = URLEncoder.encode(text, "UTF-8")
        val urlStr =
            "https://clients5.google.com/translate_a/t?client=dict-chrome-ex&sl=$sourceLang&tl=$targetLang&q=$encoded"
        val body = httpGet(urlStr)
        return parseClients5TResponse(body, sourceLang)
    }

    private fun translateMyMemory(text: String, sourceLang: String, targetLang: String): TranslationResult {
        val src = if (sourceLang == "auto") "es" else sourceLang
        val encoded = URLEncoder.encode(text, "UTF-8")
        val langPair = URLEncoder.encode("$src|$targetLang", "UTF-8")
        val urlStr = "https://api.mymemory.translated.net/get?q=$encoded&langpair=$langPair"
        val body = httpGet(urlStr)
        val root = MiniJson.parse(body) as? Map<*, *> ?: error("Invalid MyMemory payload")
        val responseData = root["responseData"] as? Map<*, *>
        val translated = (responseData?.get("translatedText") as? String).orEmpty().trim()
        if (translated.isEmpty()) error("Empty MyMemory response")
        return TranslationResult(
            translatedText = translated,
            romanization = null,
            detectedSourceCode = src,
        )
    }

    private fun httpGet(urlStr: String): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 6_000
            readTimeout = 8_000
            setRequestProperty("User-Agent", "Mozilla/5.0")
            setRequestProperty("Accept", "application/json")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                error("HTTP $code")
            }
            BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { reader ->
                return reader.readText()
            }
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        /**
         * Parses the standard Google Translate GTX JSON array response:
         * [
         *   [
         *     ["你好，你好吗？", "Hola, ¿cómo estás?", null, null, 10],
         *     [null, null, "Nǐ hǎo, nǐ hǎo ma?", null]
         *   ],
         *   null,
         *   "es",
         *   ...
         * ]
         */
        fun parseGoogleGtxResponse(jsonBody: String): TranslationResult {
            val root = MiniJson.parse(jsonBody) as? List<*> ?: error("Invalid translation payload")
            val segments = root.getOrNull(0) as? List<*> ?: error("Invalid translation payload")

            val translatedBuilder = StringBuilder()
            val romanBuilder = StringBuilder()

            for (item in segments) {
                val seg = item as? List<*> ?: continue
                val translatedPart = seg.getOrNull(0) as? String
                if (!translatedPart.isNullOrEmpty()) {
                    translatedBuilder.append(translatedPart)
                }
                // Index 2 in the trailing romanization segment holds the target romanization / Pinyin!
                if (seg.getOrNull(0) == null) {
                    val roman = seg.getOrNull(2) as? String
                    if (!roman.isNullOrEmpty()) {
                        if (romanBuilder.isNotEmpty()) romanBuilder.append(' ')
                        romanBuilder.append(roman)
                    }
                }
            }

            val translated = translatedBuilder.toString().trim()
            if (translated.isEmpty()) error("Empty translation result")

            val roman = romanBuilder.toString().trim().takeIf { it.isNotEmpty() }
            val detected = (root.getOrNull(2) as? String)?.takeIf { it.isNotEmpty() }

            return TranslationResult(
                translatedText = translated,
                romanization = roman,
                detectedSourceCode = detected,
            )
        }

        /**
         * Parses `clients5.google.com/translate_a/t` responses:
         * - With sl=auto: `[["Good morning.", "es"]]`
         * - With explicit sl: `["Good morning."]`
         */
        fun parseClients5TResponse(jsonBody: String, sourceLang: String): TranslationResult {
            val root = MiniJson.parse(jsonBody) as? List<*> ?: error("Invalid clients5 /t response")
            if (root.isEmpty()) error("Empty clients5 /t response")
            val first = root[0]
            return if (first is List<*>) {
                val translated = (first.getOrNull(0) as? String).orEmpty().trim()
                if (translated.isEmpty()) error("Empty clients5 /t translation")
                val detected = (first.getOrNull(1) as? String)?.takeIf { it.isNotEmpty() }
                TranslationResult(
                    translatedText = translated,
                    romanization = null,
                    detectedSourceCode = detected,
                )
            } else {
                val translated = (first as? String).orEmpty().trim()
                if (translated.isEmpty()) error("Empty clients5 /t translation")
                TranslationResult(
                    translatedText = translated,
                    romanization = null,
                    detectedSourceCode = sourceLang.takeIf { it != "auto" },
                )
            }
        }
    }
}

/**
 * Tiny zero-dependency RFC-8259 JSON parser (handles nested arrays, objects,
 * strings with `\uXXXX` escapes, numbers, booleans, and null) so OnlineTranslator
 * works identically on Android devices and JVM unit tests with zero external libraries.
 */
private object MiniJson {
    fun parse(input: String): Any? {
        val parser = Parser(input)
        return parser.parseValue()
    }

    private class Parser(private val s: String) {
        private var pos = 0

        fun parseValue(): Any? {
            skipWhitespace()
            if (pos >= s.length) error("Unexpected end of JSON")
            return when (s[pos]) {
                '[' -> parseArray()
                '{' -> parseObject()
                '"' -> parseString()
                't' -> { expect("true"); true }
                'f' -> { expect("false"); false }
                'n' -> { expect("null"); null }
                else -> parseNumber()
            }
        }

        private fun parseArray(): List<Any?> {
            pos++ // '['
            val list = ArrayList<Any?>()
            skipWhitespace()
            if (pos < s.length && s[pos] == ']') {
                pos++
                return list
            }
            while (pos < s.length) {
                list.add(parseValue())
                skipWhitespace()
                if (pos < s.length && s[pos] == ',') {
                    pos++
                } else if (pos < s.length && s[pos] == ']') {
                    pos++
                    return list
                } else {
                    error("Expected ',' or ']' at $pos")
                }
            }
            error("Unterminated JSON array")
        }

        private fun parseObject(): Map<String, Any?> {
            pos++ // '{'
            val map = LinkedHashMap<String, Any?>()
            skipWhitespace()
            if (pos < s.length && s[pos] == '}') {
                pos++
                return map
            }
            while (pos < s.length) {
                skipWhitespace()
                val key = parseString()
                skipWhitespace()
                if (pos >= s.length || s[pos] != ':') error("Expected ':' at $pos")
                pos++
                map[key] = parseValue()
                skipWhitespace()
                if (pos < s.length && s[pos] == ',') {
                    pos++
                } else if (pos < s.length && s[pos] == '}') {
                    pos++
                    return map
                } else {
                    error("Expected ',' or '}' at $pos")
                }
            }
            error("Unterminated JSON object")
        }

        private fun parseString(): String {
            if (pos >= s.length || s[pos] != '"') error("Expected '\"' at $pos")
            pos++
            val sb = StringBuilder()
            while (pos < s.length) {
                val ch = s[pos++]
                if (ch == '"') return sb.toString()
                if (ch == '\\') {
                    if (pos >= s.length) error("Unterminated escape")
                    when (val esc = s[pos++]) {
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        '/' -> sb.append('/')
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            val hex = s.substring(pos, pos + 4)
                            sb.append(hex.toInt(16).toChar())
                            pos += 4
                        }
                        else -> sb.append(esc)
                    }
                } else {
                    sb.append(ch)
                }
            }
            error("Unterminated JSON string")
        }

        private fun parseNumber(): Number {
            val start = pos
            while (pos < s.length && s[pos] in "0123456789+-.eE") pos++
            val token = s.substring(start, pos)
            return token.toLongOrNull() ?: token.toDouble()
        }

        private fun expect(literal: String) {
            if (!s.startsWith(literal, pos)) error("Expected '$literal' at $pos")
            pos += literal.length
        }

        private fun skipWhitespace() {
            while (pos < s.length && s[pos].isWhitespace()) pos++
        }
    }
}
