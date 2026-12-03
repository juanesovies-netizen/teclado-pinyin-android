package com.pinyin.keyboard.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File
import java.io.FileInputStream

class HanziDictionaryTest {

    companion object {
        private lateinit var dictionary: HanziDictionary

        @BeforeClass
        @JvmStatic
        fun setUpClass() {
            dictionary = HanziDictionary()
            val assetFile = listOf(
                File("src/main/assets/pinyin_dict.tsv.gz"),
                File("app/src/main/assets/pinyin_dict.tsv.gz"),
            ).first { it.exists() }
            FileInputStream(assetFile).use { stream ->
                dictionary.loadFromStream(stream, isGzip = true)
            }
        }
    }

    @Test
    fun dictionaryContainsExtensiveVocabulary() {
        assertTrue("Expected > 100,000 phrase keys, got ${dictionary.phraseKeyCount}", dictionary.phraseKeyCount > 100_000)
        assertTrue("Expected > 380 syllables, got ${dictionary.singleSyllableCount}", dictionary.singleSyllableCount > 380)
    }

    @Test
    fun phraseLookupMatchesCommonModernAndIdiomWords() {
        assertEquals("你好", dictionary.lookup("nihao").first().hanzi)
        assertEquals("中国", dictionary.lookup("zhongguo").first().hanzi)
        assertEquals("西班牙", dictionary.lookup("xibanya").first().hanzi)
        assertEquals("人工智能", dictionary.lookup("rengongzhineng").first().hanzi)
        assertTrue(dictionary.lookup("yijuliangde").any { it.hanzi == "一举两得" })
        assertTrue(dictionary.lookup("wuyanwuyu").isNotEmpty() || dictionary.lookup("yixin").any { it.hanzi == "一心" })
        assertTrue(dictionary.lookup("chengyu").any { it.hanzi == "成语" })
        assertTrue(dictionary.lookup("jisuanji").any { it.hanzi == "计算机" })
        assertTrue(dictionary.lookup("gelunbiya").any { it.hanzi == "哥伦比亚" })
    }

    @Test
    fun toneFilteringPrioritizesRequestedTone() {
        val ma1 = dictionary.lookup("ma1")
        assertTrue("Expected 妈 in top 3 for ma1, got ${ma1.take(5).map { it.hanzi }}", ma1.take(3).any { it.hanzi == "妈" })

        val ma3 = dictionary.lookup("mǎ")
        assertTrue("Expected 马 in top 3 for mǎ, got ${ma3.take(5).map { it.hanzi }}", ma3.take(3).any { it.hanzi == "马" })

        val ma4 = dictionary.lookup("ma4")
        assertTrue("Expected 骂 in top 3 for ma4, got ${ma4.take(5).map { it.hanzi }}", ma4.take(3).any { it.hanzi == "骂" })
    }

    @Test
    fun multiSyllablePartialConsumptionWorks() {
        val results = dictionary.lookup("nihaoma")
        assertEquals("你好吗", results.first().hanzi)

        val chained = dictionary.lookup("nihaozhongguo")
        val nihaoCandidate = chained.first { it.hanzi == "你好" }
        assertEquals(5, nihaoCandidate.consumedInputLength)
    }
}
