package com.apkscode.neontranslate.data

/**
 * Fragmento de texto listo para enviar a un servicio de traducción.
 *
 * [suffix] conserva los espacios, saltos de línea y párrafos que había después
 * del fragmento. Al unir las traducciones se reinyecta el sufijo original para
 * no perder el formato del texto.
 */
data class TextChunk(
    val text: String,
    val suffix: String = "",
)

/**
 * Divide texto largo sin romper palabras y sin perder saltos de línea.
 *
 * El límite se mide en bytes UTF-8 porque algunos servicios (MyMemory) limitan
 * la petición por bytes y no por caracteres.
 */
object TextChunker {

    private val TOKENS = Regex("\\s+|\\S+")

    fun chunk(text: String, maxBytes: Int = 450): List<TextChunk> {
        require(maxBytes >= 4) { "maxBytes debe ser al menos 4" }
        if (text.isEmpty()) return emptyList()

        val chunks = mutableListOf<TextChunk>()
        val current = StringBuilder()
        val pendingWhitespace = StringBuilder()

        fun flush() {
            val value = current.toString().trim()
            if (value.isNotEmpty()) {
                chunks.add(TextChunk(value, pendingWhitespace.toString()))
            }
            current.clear()
            pendingWhitespace.clear()
        }

        TOKENS.findAll(text).forEach { match ->
            val token = match.value
            if (token.isBlank()) {
                pendingWhitespace.append(token)
                return@forEach
            }

            val separator = if (current.isEmpty()) "" else pendingWhitespace.toString()
            val candidate = current.toString() + separator + token
            if (candidate.toByteArray(Charsets.UTF_8).size <= maxBytes) {
                current.append(separator).append(token)
                pendingWhitespace.clear()
                return@forEach
            }

            // El espacio que había delante del token pertenece al fragmento
            // anterior; flush() lo guarda como sufijo.
            flush()

            if (token.toByteArray(Charsets.UTF_8).size <= maxBytes) {
                current.append(token)
            } else {
                val pieces = splitByUtf8Bytes(token, maxBytes)
                pieces.forEachIndexed { index, piece ->
                    if (index == pieces.lastIndex) {
                        current.append(piece)
                    } else {
                        chunks.add(TextChunk(piece, ""))
                    }
                }
            }
        }

        if (current.isNotEmpty()) {
            chunks.add(TextChunk(current.toString().trim(), pendingWhitespace.toString()))
        } else if (pendingWhitespace.isNotEmpty() && chunks.isNotEmpty()) {
            val last = chunks.removeAt(chunks.lastIndex)
            chunks.add(last.copy(suffix = last.suffix + pendingWhitespace.toString()))
        }

        return chunks.ifEmpty { listOf(TextChunk(text.trim(), "")) }
    }

    /**
     * Reconstruye el texto final con las traducciones y los separadores
     * originales. Si falta una traducción se conserva el fragmento original.
     */
    fun join(chunks: List<TextChunk>, translations: List<String>): String = buildString {
        chunks.forEachIndexed { index, chunk ->
            val translated = translations.getOrNull(index)?.trim().orEmpty()
            append(translated.ifEmpty { chunk.text })
            append(chunk.suffix)
        }
    }.trim()

    private fun splitByUtf8Bytes(value: String, maxBytes: Int): List<String> {
        val pieces = mutableListOf<String>()
        val current = StringBuilder()
        var currentBytes = 0
        var index = 0
        while (index < value.length) {
            val codePoint = value.codePointAt(index)
            val charCount = Character.charCount(codePoint)
            val piece = String(Character.toChars(codePoint))
            val pieceBytes = piece.toByteArray(Charsets.UTF_8).size
            if (current.isNotEmpty() && currentBytes + pieceBytes > maxBytes) {
                pieces.add(current.toString())
                current.clear()
                currentBytes = 0
            }
            current.append(piece)
            currentBytes += pieceBytes
            index += charCount
        }
        if (current.isNotEmpty()) pieces.add(current.toString())
        return pieces
    }
}
