package com.apkscode.neontranslate.data

data class Language(val code: String, val name: String)

object Languages {
    val AUTO = Language("auto", "Detectar automáticamente")
    val ALL = listOf(
        Language("es", "Español"),
        Language("en", "Inglés"),
        Language("pt", "Portugués"),
        Language("fr", "Francés"),
        Language("de", "Alemán"),
        Language("it", "Italiano"),
        Language("ru", "Ruso"),
        Language("zh", "Chino"),
        Language("ja", "Japonés"),
        Language("ko", "Coreano"),
        Language("ar", "Árabe"),
        Language("hi", "Hindi"),
    )

    fun label(code: String): String = when (code) {
        "auto" -> "AUTO • DETECTAR"
        else -> ALL.firstOrNull { it.code == code }?.name ?: code.uppercase()
    }

    fun isSupported(code: String): Boolean = code == "auto" || ALL.any { it.code == code }
}

data class Detection(val code: String, val confidence: Float)

object LanguageDetector {
    private val latinWords = mapOf(
        "es" to listOf(
            "el", "la", "los", "las", "de", "que", "y", "en", "un", "una", "por", "con",
            "para", "es", "no", "me", "mi", "tu", "su", "hola", "gracias", "por favor",
            "buenos días", "cómo estás", "qué tal", "mucho gusto", "buenas noches",
        ),
        "en" to listOf(
            "the", "and", "you", "are", "is", "in", "of", "to", "for", "with", "my",
            "your", "hello", "thanks", "thank you", "please", "good morning", "how are you",
        ),
        "pt" to listOf(
            "o", "a", "os", "as", "de", "que", "e", "em", "um", "uma", "por", "com",
            "para", "é", "não", "meu", "sua", "olá", "obrigado", "por favor", "bom dia",
            "como vai", "tudo bem",
        ),
        "fr" to listOf(
            "le", "la", "les", "de", "des", "et", "est", "dans", "un", "une", "pour",
            "avec", "je", "vous", "bonjour", "merci", "s il vous plaît", "comment allez vous",
        ),
        "de" to listOf(
            "der", "die", "das", "und", "ist", "in", "den", "ein", "eine", "für", "mit",
            "ich", "du", "hallo", "danke", "bitte", "guten tag", "wie geht es dir",
        ),
        "it" to listOf(
            "il", "lo", "la", "i", "gli", "di", "che", "e", "in", "un", "una", "per",
            "con", "io", "tu", "ciao", "grazie", "per favore", "buongiorno", "come stai",
        ),
    )

    fun detectCandidates(text: String): List<Detection> {
        val clean = text.trim()
        if (clean.isEmpty()) return listOf(Detection("en", 0.3f))

        val script = detectByScript(clean)
        if (script != null) return listOf(script)

        val normalized = normalize(clean)
        val tokens = normalized.split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotBlank() }.toSet()
        val scored = latinWords.mapNotNull { (lang, words) ->
            var score = 0f
            words.forEach { word ->
                if (word.contains(' ')) {
                    if (normalized.contains(word)) score += 2.5f
                } else if (word in tokens) {
                    score += 1f
                }
            }
            if (clean.contains('¿') || clean.contains('¡')) score += 1f
            if (score > 0f) lang to score else null
        }.sortedByDescending { it.second }

        if (scored.isEmpty()) return listOf(Detection("en", 0.35f))
        val maxScore = scored.first().second
        return scored.map { (lang, score) ->
            Detection(lang, (0.4f + 0.55f * (score / maxScore)).coerceIn(0.4f, 0.95f))
        }
    }

    fun detect(text: String): Detection = detectCandidates(text).first()

    private fun detectByScript(text: String): Detection? {
        val cyrillic = text.count { it in '\u0400'..'\u04FF' }
        val kana = text.count { it in '\u3040'..'\u30FF' }
        val han = text.count { it in '\u4E00'..'\u9FFF' }
        val hangul = text.count { it in '\uAC00'..'\uD7AF' }
        val arabic = text.count { it in '\u0600'..'\u06FF' }
        val devanagari = text.count { it in '\u0900'..'\u097F' }
        val letters = text.count { it.isLetter() }.coerceAtLeast(1)
        return when {
            kana > 0 -> Detection("ja", 0.95f)
            hangul > 0 -> Detection("ko", 0.95f)
            han > letters / 3 -> Detection("zh", 0.95f)
            cyrillic > letters / 3 -> Detection("ru", 0.95f)
            arabic > letters / 3 -> Detection("ar", 0.95f)
            devanagari > letters / 3 -> Detection("hi", 0.95f)
            else -> null
        }
    }

    private fun normalize(text: String): String = java.text.Normalizer
        .normalize(text.lowercase(), java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{M}"), "")
        .replace(Regex("[¿¡]"), "")
}
