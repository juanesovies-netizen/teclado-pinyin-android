package com.pinyin.keyboard.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File
import java.io.FileInputStream

class NextWordPredictorTest {

    companion object {
        private lateinit var predictor: NextWordPredictor

        @BeforeClass
        @JvmStatic
        fun setUpClass() {
            predictor = NextWordPredictor()
            val assetFile = listOf(
                File("src/main/assets/next_words.gzbin"),
                File("app/src/main/assets/next_words.gzbin"),
            ).first { it.exists() }
            FileInputStream(assetFile).use { stream ->
                predictor.loadFromStream(stream, isGzip = true)
            }
        }
    }

    @Test
    fun datasetHasExtensiveTriggersForAllLanguages() {
        assertTrue(predictor.spanishTriggerCount >= 200)
        assertTrue(predictor.englishTriggerCount >= 200)
        assertTrue(predictor.pinyinTriggerCount >= 400)
        assertTrue(predictor.hanziTriggerCount >= 20_000)
    }

    @Test
    fun englishNextWordPredictionsMatchNaturalConversation() {
        assertEquals("are", predictor.predictEnglishNext("how ").first())
        assertEquals("you", predictor.predictEnglishNext("how are ").first())
        assertEquals("you", predictor.predictEnglishNext("thank ").first())
        assertEquals("morning", predictor.predictEnglishNext("good ").first())
        assertTrue("I" in predictor.predictEnglishNext("and "))

        predictor.learnEnglishPair("customword", "rocks")
        assertEquals("rocks", predictor.predictEnglishNext("customword ").first())
    }

    @Test
    fun spanishNextWordPredictionsMatchNaturalConversation() {
        val afterComo = predictor.predictSpanishNext("como ")
        assertEquals("estás", afterComo.first())
        assertTrue("te" in afterComo)

        val afterComoAccented = predictor.predictSpanishNext("Hola, cómo ")
        assertEquals("estás", afterComoAccented.first())

        assertEquals("días", predictor.predictSpanishNext("buenos ").first())
        assertEquals("gracias", predictor.predictSpanishNext("muchas ").first())
        assertEquals("favor", predictor.predictSpanishNext("por ").first())
        assertTrue("bien" in predictor.predictSpanishNext("como estás "))
    }

    @Test
    fun pinyinNextWordPredictionsReturnToneMarkedWords() {
        val afterNi = predictor.predictPinyinNext("nǐ ")
        assertEquals("hǎo", afterNi.first())

        val afterNiHao = predictor.predictPinyinNext("nǐ hǎo ")
        assertEquals("ma", afterNiHao.first())

        assertTrue("rén" in predictor.predictPinyinNext("zhōngguó "))
        assertTrue("yǔ" in predictor.predictPinyinNext("xībānyá "))
    }

    @Test
    fun hanziNextWordPredictionsChainNaturally() {
        assertEquals("好", predictor.predictHanziNext("你").first())
        assertEquals("吗", predictor.predictHanziNext("你好").first())
        assertEquals("智能", predictor.predictHanziNext("人工").first())
        assertTrue("语" in predictor.predictHanziNext("西班牙"))
        assertTrue("科学" in predictor.predictHanziNext("计算机"))
    }

    @Test
    fun onDeviceBigramLearningPrioritizesUserPairs() {
        predictor.learnSpanishPair("proyecto", "increíble")
        assertEquals("increíble", predictor.predictSpanishNext("proyecto ").first())

        predictor.learnHanziPair("代码", "优雅")
        assertEquals("优雅", predictor.predictHanziNext("代码").first())
    }
}
