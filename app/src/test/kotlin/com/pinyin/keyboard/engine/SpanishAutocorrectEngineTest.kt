package com.pinyin.keyboard.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File
import java.io.FileInputStream

class SpanishAutocorrectEngineTest {

    companion object {
        private lateinit var engine: SpanishAutocorrectEngine

        @BeforeClass
        @JvmStatic
        fun setUpClass() {
            engine = SpanishAutocorrectEngine()
            val assetFile = listOf(
                File("src/main/assets/es_dict.tsv.gz"),
                File("app/src/main/assets/es_dict.tsv.gz"),
            ).first { it.exists() }
            FileInputStream(assetFile).use { stream ->
                engine.loadFromStream(stream, isGzip = true)
            }
        }
    }

    @Test
    fun lexiconIsExtensive() {
        assertTrue("Expected > 500,000 Spanish words, got ${engine.wordCount}", engine.wordCount > 500_000)
        assertTrue(engine.isValidWord("español"))
        assertTrue(engine.isValidWord("hablábamos"))
        assertTrue(engine.isValidWord("programación"))
        assertTrue(engine.isValidWord("murciélago"))
    }

    @Test
    fun restoresMissingAccentsAndEnye() {
        assertEquals("también", engine.suggest("tambien").autoCorrection)
        assertEquals("canción", engine.suggest("cancion").autoCorrection)
        assertEquals("mañana", engine.suggest("manana").autoCorrection)
        assertEquals("español", engine.suggest("espanol").autoCorrection)
        assertEquals("después", engine.suggest("despues").autoCorrection)
        assertEquals("corazón", engine.suggest("corazon").autoCorrection)
        assertEquals("teléfono", engine.suggest("telefono").autoCorrection)
        assertEquals("información", engine.suggest("informacion").autoCorrection)
        assertEquals("música", engine.suggest("musica").autoCorrection)
        assertEquals("difícil", engine.suggest("dificil").autoCorrection)
        assertEquals("fácil", engine.suggest("facil").autoCorrection)
        assertEquals("rápido", engine.suggest("rapido").autoCorrection)
    }

    @Test
    fun preservesCapitalization() {
        assertEquals("Español", engine.suggest("Espanol").autoCorrection)
        assertEquals("TAMBIÉN", engine.suggest("TAMBIEN").autoCorrection)
        assertEquals("Mañana", engine.suggest("Manana").autoCorrection)
    }

    @Test
    fun correctsTranspositionsAndTypos() {
        assertEquals("hola", engine.suggest("hloa").autoCorrection)
        assertEquals("porque", engine.suggest("porqeu").autoCorrection)
        assertEquals("hola", engine.suggest("holaa").autoCorrection)
        assertEquals("teclado", engine.suggest("tehclado").autoCorrection)
        assertEquals("trabajo", engine.suggest("trabjao").autoCorrection)
        assertEquals("español", engine.suggest("españl").autoCorrection)
    }

    @Test
    fun validWordsAreNotCorruptedButOfferAccentedSuggestions() {
        val esta = engine.suggest("esta")
        assertNull(esta.autoCorrection)
        assertTrue("Expected está in suggestions for esta, got ${esta.suggestions}", "está" in esta.suggestions)

        assertNull(engine.suggest("casa").autoCorrection)
        assertNull(engine.suggest("estudiando").autoCorrection)
        assertNull(engine.suggest("hablábamos").autoCorrection)
    }
}
