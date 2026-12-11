package com.apkscode.neontranslate.voice

/** Divide un texto en frases cortas para los motores de voz, que fallan con textos largos. */
internal object SpeechText {

    private val sentenceEnd = Regex("(?<=[.!?…。！？\\n])\\s*")

    fun split(text: String, maxChars: Int): List<String> {
        val clean = text.trim()
        if (clean.isEmpty()) return emptyList()
        val out = mutableListOf<String>()
        val current = StringBuilder()
        fun flush() {
            val value = current.toString().trim()
            if (value.isNotEmpty()) out += value
            current.clear()
        }
        for (sentence in clean.split(sentenceEnd).filter { it.isNotBlank() }) {
            if (sentence.length > maxChars) {
                flush()
                out += cutLong(sentence, maxChars)
                continue
            }
            if (current.isNotEmpty() && current.length + 1 + sentence.length > maxChars) flush()
            if (current.isNotEmpty()) current.append(' ')
            current.append(sentence.trim())
        }
        flush()
        return out
    }

    private fun cutLong(sentence: String, maxChars: Int): List<String> {
        val pieces = mutableListOf<String>()
        var rest = sentence.trim()
        while (rest.length > maxChars) {
            var cut = rest.lastIndexOfAny(charArrayOf(',', ';', ':', ' ', '、', '，'), maxChars)
            if (cut < maxChars / 3) cut = maxChars
            pieces += rest.substring(0, cut).trim()
            rest = rest.substring(cut).trim()
        }
        if (rest.isNotEmpty()) pieces += rest
        return pieces.filter { it.isNotBlank() }
    }
}
