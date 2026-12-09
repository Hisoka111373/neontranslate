package com.apkscode.neontranslate.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Test

class OnlineTranslatorTest {

    @Test
    fun `parses a normal MyMemory response`() {
        val body = """
            {
              "responseStatus": 200,
              "responseData": {"translatedText": "Hello world"},
              "matches": [
                {"translation": "Hello world", "quality": "80", "target": "en-GB"}
              ]
            }
        """.trimIndent()
        val result = OnlineTranslator.parseMyMemory(body, "Hola mundo", "es", "en")
        assertEquals("Hello world", result)
    }

    @Test
    fun `ignores warning matches and picks the best valid one`() {
        val body = """
            {
              "responseStatus": 200,
              "responseData": {"translatedText": "Hola"},
              "matches": [
                {"translation": "MYMEMORY WARNING: LIMIT", "quality": "90", "target": "es"},
                {"translation": "Hola amigo", "quality": "70", "target": "es"}
              ]
            }
        """.trimIndent()
        val result = OnlineTranslator.parseMyMemory(body, "Hello friend", "en", "es")
        assertEquals("Hola amigo", result)
    }

    @Test
    fun `throws when the service reports an error`() {
        val body = """{"responseStatus": 429, "responseDetails": "Too many requests"}"""
        val error = assertThrows(IllegalStateException::class.java) {
            OnlineTranslator.parseMyMemory(body, "Hola", "es", "en")
        }
        assertNotNull(error.message)
    }

    @Test
    fun `decodes the most common html entities`() {
        val decoded = OnlineTranslator.decodeHtml("&quot;Hola&quot; &amp; adiós&#33;")
        assertEquals("\"Hola\" & adiós!", decoded)
    }

    @Test
    fun `decodes numeric entities`() {
        assertEquals("á é", OnlineTranslator.decodeHtml("&#225; &#xe9;"))
    }
}
