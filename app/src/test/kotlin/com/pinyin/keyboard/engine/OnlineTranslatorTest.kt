package com.pinyin.keyboard.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OnlineTranslatorTest {

    @Test
    fun parsesChineseTranslationWithPinyinRomanizationAndDetectedLanguage() {
        val payload = """
            [
              [
                ["你好，你好吗？", "Hola, ¿cómo estás?", null, null, 10],
                [null, null, "Nǐ hǎo, nǐ hǎo ma?", null]
              ],
              null,
              "es",
              null,
              null,
              null,
              1.0
            ]
        """.trimIndent()

        val result = OnlineTranslator.parseGoogleGtxResponse(payload)
        assertEquals("你好，你好吗？", result.translatedText)
        assertEquals("Nǐ hǎo, nǐ hǎo ma?", result.romanization)
        assertEquals("es", result.detectedSourceCode)
    }

    @Test
    fun parsesMultiSegmentTranslationWithoutRomanization() {
        val payload = """
            [
              [
                ["Good morning. ", "Buenos días. ", null, null, 10],
                ["How are you?", "¿Cómo estás?", null, null, 10]
              ],
              null,
              "es"
            ]
        """.trimIndent()

        val result = OnlineTranslator.parseGoogleGtxResponse(payload)
        assertEquals("Good morning. How are you?", result.translatedText)
        assertNull(result.romanization)
        assertEquals("es", result.detectedSourceCode)
    }

    @Test
    fun catalogIncludesOver100LanguagesAndAccentInsensitiveSearch() {
        assertTrue(
            "Expected at least 100 target languages, got ${TranslationLanguages.ALL_TARGETS.size}",
            TranslationLanguages.ALL_TARGETS.size >= 100,
        )
        assertEquals("Chino (simplificado)", TranslationLanguages.findByCode("zh-CN").displayName)
        assertEquals("Chino (simplificado)", TranslationLanguages.findByCode("zh").displayName)
        assertTrue(TranslationLanguages.isChineseCode("zh-CN"))
        assertTrue(TranslationLanguages.isChineseCode("zh-TW"))

        val japResults = TranslationLanguages.search("japones", includeAuto = false)
        assertTrue(japResults.any { it.code == "ja" })

        val autoResults = TranslationLanguages.search("auto", includeAuto = true)
        assertTrue(autoResults.any { it.code == "auto" })
    }

    @Test
    fun parsesClients5TAutoAndExplicitResponses() {
        val autoRes = OnlineTranslator.parseClients5TResponse("""[["你好吗","es"]]""", "auto")
        assertEquals("你好吗", autoRes.translatedText)
        assertEquals("es", autoRes.detectedSourceCode)

        val explicitRes = OnlineTranslator.parseClients5TResponse("""["你好吗"]""", "es")
        assertEquals("你好吗", explicitRes.translatedText)
        assertEquals("es", explicitRes.detectedSourceCode)
    }
}
