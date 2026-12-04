package com.pinyin.keyboard.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File
import java.io.FileInputStream

class EnglishAutocorrectEngineTest {

    companion object {
        private lateinit var engine: EnglishAutocorrectEngine

        @BeforeClass
        @JvmStatic
        fun setUpClass() {
            engine = EnglishAutocorrectEngine()
            val assetFile = listOf(
                File("src/main/assets/en_dict.gzbin"),
                File("app/src/main/assets/en_dict.gzbin"),
            ).first { it.exists() }
            FileInputStream(assetFile).use { stream ->
                engine.loadFromStream(stream, isGzip = true)
            }
        }
    }

    @Test
    fun lexiconIsExtensive() {
        assertTrue("Expected > 100,000 English words, got ${engine.wordCount}", engine.wordCount > 100_000)
        assertTrue(engine.isValidWord("keyboard"))
        assertTrue(engine.isValidWord("programming"))
        assertTrue(engine.isValidWord("don't"))
        assertTrue(engine.isValidWord("beautiful"))
    }

    @Test
    fun restoresContractionsAndCapitalizesPronounI() {
        assertEquals("don't", engine.suggest("dont").autoCorrection)
        assertEquals("can't", engine.suggest("cant").autoCorrection)
        assertEquals("won't", engine.suggest("wont").autoCorrection)
        assertEquals("I'm", engine.suggest("im").autoCorrection)
        assertEquals("I'm", engine.suggest("i'm").autoCorrection)
        assertEquals("I", engine.suggest("i").autoCorrection)
        assertEquals("you're", engine.suggest("youre").autoCorrection)
        assertEquals("didn't", engine.suggest("didnt").autoCorrection)
        assertEquals("that's", engine.suggest("thats").autoCorrection)
    }

    @Test
    fun correctsCommonTyposAndTranspositions() {
        assertEquals("the", engine.suggest("teh").autoCorrection)
        assertEquals("because", engine.suggest("becuase").autoCorrection)
        assertEquals("receive", engine.suggest("recieve").autoCorrection)
        assertEquals("definitely", engine.suggest("definately").autoCorrection)
        assertEquals("tomorrow", engine.suggest("tommorow").autoCorrection)
        assertEquals("friend", engine.suggest("freind").autoCorrection)
    }

    @Test
    fun preservesCapitalizationAndLearnsVerbatimWords() {
        assertEquals("Because", engine.suggest("Becuase").autoCorrection)
        assertEquals("DON'T", engine.suggest("DONT").autoCorrection)

        val unknown = "JuanesTech"
        assertTrue(!engine.isValidWord(unknown))
        engine.learnWord(unknown)
        assertTrue(engine.isValidWord(unknown))
        assertNull(engine.suggest(unknown).autoCorrection)
    }
}
