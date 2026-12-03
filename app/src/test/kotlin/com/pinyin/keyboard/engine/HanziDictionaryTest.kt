package com.pinyin.keyboard.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.BufferedReader
import java.io.File
import java.io.FileReader

class HanziDictionaryTest {

    private lateinit var dictionary: HanziDictionary

    @Before
    fun setUp() {
        dictionary = HanziDictionary()
        val assetFile = listOf(
            File("src/main/assets/pinyin_dict.tsv"),
            File("app/src/main/assets/pinyin_dict.tsv"),
        ).first { it.exists() }
        BufferedReader(FileReader(assetFile, Charsets.UTF_8)).use { reader ->
            dictionary.loadFromReader(reader)
        }
    }

    @Test
    fun phraseLookupMatchesCommonWords() {
        val nihao = dictionary.lookup("nihao")
        assertTrue(nihao.isNotEmpty())
        assertEquals("你好", nihao.first().hanzi)

        val zhongguo = dictionary.lookup("zhongguo")
        assertEquals("中国", zhongguo.first().hanzi)

        val xibanya = dictionary.lookup("xibanya")
        assertEquals("西班牙", xibanya.first().hanzi)
    }

    @Test
    fun toneFilteringPrioritizesRequestedTone() {
        val ma1 = dictionary.lookup("ma1")
        assertTrue(ma1.take(3).any { it.hanzi == "妈" })

        val ma3 = dictionary.lookup("mǎ")
        assertTrue(ma3.take(3).any { it.hanzi == "马" })

        val ma4 = dictionary.lookup("ma4")
        assertEquals("骂", ma4.first().hanzi)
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
