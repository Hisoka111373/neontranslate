package com.apkscode.neontranslate.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeechTextTest {

    @Test
    fun `short text stays in one piece`() {
        assertEquals(listOf("Hola mundo."), SpeechText.split("Hola mundo.", 180))
    }

    @Test
    fun `splits by sentences and keeps them under the limit`() {
        val text = "Primera frase corta. Segunda frase un poco más larga que la anterior. Tercera."
        val parts = SpeechText.split(text, 40)
        assertTrue(parts.all { it.length <= 40 })
        assertEquals(text.replace(" ", ""), parts.joinToString("").replace(" ", ""))
    }

    @Test
    fun `cuts a very long sentence without losing words`() {
        val text = (1..80).joinToString(" ") { "palabra$it" }
        val parts = SpeechText.split(text, 100)
        assertTrue(parts.size > 1)
        assertTrue(parts.all { it.length <= 100 })
        assertEquals(text.replace(" ", ""), parts.joinToString("").replace(" ", ""))
    }

    @Test
    fun `blank text gives nothing`() {
        assertTrue(SpeechText.split("  \n ", 100).isEmpty())
    }
}
