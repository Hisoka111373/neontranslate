package com.apkscode.neontranslate.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryCodecTest {

    private fun sample(id: Long = 1L) = TranslationHistoryItem(
        id = id,
        source = "es",
        target = "en",
        input = "Hola mundo",
        output = "Hello world",
        provider = TranslationProvider.ONLINE,
    )

    @Test
    fun `round trip keeps every field`() {
        val items = listOf(sample(1L), sample(2L).copy(provider = TranslationProvider.DICTIONARY))
        assertEquals(items, HistoryCodec.decode(HistoryCodec.encode(items)))
    }

    @Test
    fun `empty or corrupt input returns an empty list`() {
        assertTrue(HistoryCodec.decode(null).isEmpty())
        assertTrue(HistoryCodec.decode("").isEmpty())
        assertTrue(HistoryCodec.decode("no es json").isEmpty())
        assertTrue(HistoryCodec.decode("[{\"foo\":1}]").isEmpty())
    }

    @Test
    fun `unknown provider falls back to online`() {
        val raw = """
            [{"id":3,"source":"es","target":"en","input":"Hola","output":"Hi","provider":"RARO"}]
        """.trimIndent()
        val item = HistoryCodec.decode(raw).single()
        assertEquals(TranslationProvider.ONLINE, item.provider)
        assertEquals("Hi", item.output)
    }
}
