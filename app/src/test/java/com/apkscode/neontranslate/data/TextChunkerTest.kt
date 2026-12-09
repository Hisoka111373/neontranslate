package com.apkscode.neontranslate.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TextChunkerTest {

    @Test
    fun `short text stays in one chunk`() {
        val chunks = TextChunker.chunk("Hola mundo", maxBytes = 450)
        assertEquals(1, chunks.size)
        assertEquals("Hola mundo", chunks.single().text)
    }

    @Test
    fun `empty text returns no chunks`() {
        assertTrue(TextChunker.chunk("").isEmpty())
    }

    @Test
    fun `no chunk exceeds the byte limit`() {
        val text = buildString {
            repeat(400) { append("palabra$it ") }
        }
        val chunks = TextChunker.chunk(text, maxBytes = 64)
        assertTrue(chunks.isNotEmpty())
        chunks.forEach { chunk ->
            assertTrue(
                "chunk demasiado grande: ${chunk.text}",
                chunk.text.toByteArray(Charsets.UTF_8).size <= 64,
            )
        }
    }

    @Test
    fun `does not split multi byte characters`() {
        val text = "😀".repeat(200)
        val chunks = TextChunker.chunk(text, maxBytes = 17)
        assertTrue(chunks.isNotEmpty())
        val joined = chunks.joinToString("") { it.text }
        assertEquals(text, joined)
        chunks.forEach { chunk ->
            assertTrue(chunk.text.toByteArray(Charsets.UTF_8).size <= 17)
        }
    }

    @Test
    fun `preserves newlines after joining`() {
        val text = "Primera línea.\n\nSegunda línea.\nTercera línea."
        val chunks = TextChunker.chunk(text, maxBytes = 20)
        val joined = TextChunker.join(chunks, chunks.map { it.text })
        assertEquals(text, joined)
    }

    @Test
    fun `join keeps original text when a translation is missing`() {
        val chunks = TextChunker.chunk("uno dos tres", maxBytes = 4)
        val joined = TextChunker.join(chunks, listOf("uno"))
        assertTrue(joined.startsWith("uno"))
        assertTrue(joined.contains("dos"))
        assertTrue(joined.contains("tres"))
    }

    @Test
    fun `join reinserts separators between translated chunks`() {
        val chunks = TextChunker.chunk("uno dos tres cuatro", maxBytes = 8)
        val joined = TextChunker.join(chunks, chunks.map { it.text.uppercase() })
        assertEquals("UNO DOS TRES CUATRO", joined)
    }
}
