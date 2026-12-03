package com.pinyin.keyboard.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PinyinToneEngineTest {

    @Test
    fun standardTonePlacementRules() {
        // Priority 1: 'a' and 'e' always take the tone
        assertEquals("mā", PinyinToneEngine.applyToneToSyllable("ma", 1))
        assertEquals("hǎo", PinyinToneEngine.applyToneToSyllable("hao", 3))
        assertEquals("xiè", PinyinToneEngine.applyToneToSyllable("xie", 4))
        assertEquals("zhuāng", PinyinToneEngine.applyToneToSyllable("zhuang", 1))
        assertEquals("biǎo", PinyinToneEngine.applyToneToSyllable("biao", 3))

        // Priority 2: 'ou' puts tone on 'o'
        assertEquals("dōu", PinyinToneEngine.applyToneToSyllable("dou", 1))
        assertEquals("hòu", PinyinToneEngine.applyToneToSyllable("hou", 4))

        // Priority 3: last vowel (iu, ui, uo, etc.)
        assertEquals("liù", PinyinToneEngine.applyToneToSyllable("liu", 4))
        assertEquals("duì", PinyinToneEngine.applyToneToSyllable("dui", 4))
        assertEquals("guó", PinyinToneEngine.applyToneToSyllable("guo", 2))
        assertEquals("nǐ", PinyinToneEngine.applyToneToSyllable("ni", 3))
    }

    @Test
    fun umlautAndCapitalizationHandling() {
        assertEquals("nǚ", PinyinToneEngine.applyToneToSyllable("nv", 3))
        assertEquals("lǜ", PinyinToneEngine.applyToneToSyllable("lv", 4))
        assertEquals("lüè", PinyinToneEngine.applyToneToSyllable("lve", 4))
        assertEquals("Nǐ", PinyinToneEngine.applyToneToSyllable("Ni", 3))
        assertEquals("HǍO", PinyinToneEngine.applyToneToSyllable("HAO", 3))
        assertEquals("LǛ", PinyinToneEngine.applyToneToSyllable("LV", 4))
        assertEquals("lü", PinyinToneEngine.applyToneToSyllable("lv", 5))
    }

    @Test
    fun replacingExistingToneWorks() {
        assertEquals("mà", PinyinToneEngine.applyToneToSyllable("mā", 4))
        assertEquals("nǐ", PinyinToneEngine.applyToneToSyllable("ní", 3))
        assertEquals("ma", PinyinToneEngine.applyToneToSyllable("mǎ", 5))
    }

    @Test
    fun noVowelReturnsNull() {
        assertNull(PinyinToneEngine.applyToneToSyllable("zh", 1))
        assertNull(PinyinToneEngine.applyToneToSyllable("", 1))
    }

    @Test
    fun extractTrailingSyllableHandlesMultiWordAndConcatenated() {
        assertEquals("ni", PinyinToneEngine.extractTrailingSyllable("Hola ni"))
        assertEquals("hao", PinyinToneEngine.extractTrailingSyllable("nihao"))
        assertEquals("zhuang", PinyinToneEngine.extractTrailingSyllable("zhuang"))
        assertEquals("nǐ", PinyinToneEngine.extractTrailingSyllable("nǐ"))
        assertEquals("", PinyinToneEngine.extractTrailingSyllable("Hola "))
    }

    @Test
    fun segmentPinyinSplitsPhrasesCorrectly() {
        assertEquals(listOf("ni", "hao"), PinyinToneEngine.segmentPinyin("nihao"))
        assertEquals(listOf("zhong", "guo"), PinyinToneEngine.segmentPinyin("zhongguo"))
        assertEquals(listOf("xi", "ban", "ya"), PinyinToneEngine.segmentPinyin("xibanya"))
        assertEquals(listOf("ni", "hao", "ma"), PinyinToneEngine.segmentPinyin("nihaoma"))
    }
}
