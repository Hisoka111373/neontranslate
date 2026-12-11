package com.apkscode.neontranslate.data

import org.junit.Assert.assertEquals
import org.junit.Test

class LanguageDetectorTest {

    @Test
    fun `detects kana as japanese`() {
        assertEquals("ja", LanguageDetector.detect("こんにちは世界").code)
    }

    @Test
    fun `detects hangul as korean`() {
        assertEquals("ko", LanguageDetector.detect("안녕하세요").code)
    }

    @Test
    fun `detects cyrillic as russian`() {
        assertEquals("ru", LanguageDetector.detect("Привет мир").code)
    }

    @Test
    fun `detects ukrainian specific letters`() {
        assertEquals("uk", LanguageDetector.detect("Привіт, як справи?").code)
    }

    @Test
    fun `detects spanish questions with inverted marks`() {
        assertEquals("es", LanguageDetector.detect("¿Dónde está la estación de tren?").code)
    }

    @Test
    fun `empty text defaults to english`() {
        assertEquals("en", LanguageDetector.detect("   ").code)
    }

    @Test
    fun `short ambiguous words get low confidence`() {
        // "de" existe en español, francés, alemán, portugués... no debe parecer seguro.
        assert(LanguageDetector.detect("de").confidence < 0.9f)
        assert(LanguageDetector.detect("no").confidence < 0.9f)
    }

    @Test
    fun `clear sentences keep high confidence`() {
        assert(LanguageDetector.detect("el perro y la casa de mi madre es muy grande").confidence >= 0.9f)
    }
}
