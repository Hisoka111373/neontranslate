package com.apkscode.neontranslate.data

data class Language(
    val code: String,
    val name: String,
    val promptName: String = name,
)

object Languages {
    val AUTO = Language("auto", "Detectar automáticamente", "the source language")

    val ALL = listOf(
        Language("es", "Español", "Spanish"),
        Language("en", "Inglés", "English"),
        Language("pt", "Portugués", "Portuguese"),
        Language("fr", "Francés", "French"),
        Language("de", "Alemán", "German"),
        Language("it", "Italiano", "Italian"),
        Language("ru", "Ruso", "Russian"),
        Language("zh", "Chino", "Chinese"),
        Language("ja", "Japonés", "Japanese"),
        Language("ko", "Coreano", "Korean"),
        Language("ar", "Árabe", "Arabic"),
        Language("hi", "Hindi", "Hindi"),
        Language("tr", "Turco", "Turkish"),
        Language("nl", "Neerlandés", "Dutch"),
        Language("pl", "Polaco", "Polish"),
        Language("uk", "Ucraniano", "Ukrainian"),
        Language("ro", "Rumano", "Romanian"),
        Language("sv", "Sueco", "Swedish"),
        Language("da", "Danés", "Danish"),
        Language("no", "Noruego", "Norwegian"),
        Language("fi", "Finés", "Finnish"),
        Language("cs", "Checo", "Czech"),
        Language("el", "Griego", "Greek"),
        Language("he", "Hebreo", "Hebrew"),
        Language("th", "Tailandés", "Thai"),
        Language("vi", "Vietnamita", "Vietnamese"),
        Language("id", "Indonesio", "Indonesian"),
        Language("ms", "Malayo", "Malay"),
        Language("fa", "Persa", "Persian"),
        Language("ur", "Urdu", "Urdu"),
        Language("bn", "Bengalí", "Bengali"),
        Language("ta", "Tamil", "Tamil"),
        Language("te", "Telugu", "Telugu"),
        Language("mr", "Maratí", "Marathi"),
        Language("gu", "Guyaratí", "Gujarati"),
        Language("pa", "Panyabí", "Punjabi"),
        Language("sw", "Suajili", "Swahili"),
        Language("af", "Afrikáans", "Afrikaans"),
        Language("hu", "Húngaro", "Hungarian"),
        Language("bg", "Búlgaro", "Bulgarian"),
        Language("hr", "Croata", "Croatian"),
        Language("sk", "Eslovaco", "Slovak"),
        Language("sr", "Serbio", "Serbian"),
        Language("ca", "Catalán", "Catalan"),
        Language("eu", "Vasco", "Basque"),
        Language("gl", "Gallego", "Galician"),
        Language("tl", "Filipino", "Filipino"),
        Language("my", "Birmano", "Burmese"),
        Language("km", "Jemer", "Khmer"),
        Language("lo", "Lao", "Lao"),
        Language("ne", "Nepalí", "Nepali"),
        Language("si", "Cingalés", "Sinhala"),
        Language("am", "Amárico", "Amharic"),
        Language("az", "Azerbaiyano", "Azerbaijani"),
        Language("kk", "Kazajo", "Kazakh"),
        Language("uz", "Uzbeko", "Uzbek"),
        Language("hy", "Armenio", "Armenian"),
        Language("ka", "Georgiano", "Georgian"),
        Language("mn", "Mongol", "Mongolian"),
        Language("sq", "Albanés", "Albanian"),
        Language("mk", "Macedonio", "Macedonian"),
        Language("lt", "Lituano", "Lithuanian"),
        Language("lv", "Letón", "Latvian"),
        Language("et", "Estonio", "Estonian"),
        Language("is", "Islandés", "Icelandic"),
        Language("ga", "Irlandés", "Irish"),
        Language("mt", "Maltés", "Maltese"),
        Language("cy", "Galés", "Welsh"),
        Language("be", "Bielorruso", "Belarusian"),
        Language("zu", "Zulú", "Zulu"),
        Language("yo", "Yoruba", "Yoruba"),
        Language("ha", "Hausa", "Hausa"),
        Language("ig", "Igbo", "Igbo"),
        Language("so", "Somalí", "Somali"),
        Language("ps", "Pastún", "Pashto"),
        Language("ku", "Kurdo", "Kurdish"),
        Language("ky", "Kirguís", "Kyrgyz"),
        Language("tg", "Tayiko", "Tajik"),
        Language("tk", "Turcomano", "Turkmen"),
        Language("ug", "Uigur", "Uyghur"),
        Language("bo", "Tibetano", "Tibetan"),
        Language("jv", "Javanés", "Javanese"),
        Language("su", "Sondanés", "Sundanese"),
        Language("ceb", "Cebuano", "Cebuano"),
        Language("mi", "Maorí", "Maori"),
        Language("haw", "Hawaiano", "Hawaiian"),
        Language("eo", "Esperanto", "Esperanto"),
    )

    private val index: Map<String, Language> = ALL.associateBy { it.code }

    fun find(code: String): Language? = index[code]

    fun label(code: String): String = when (code) {
        "auto" -> "AUTO • DETECTAR"
        else -> index[code]?.name ?: code.uppercase()
    }

    fun promptName(code: String): String = when (code) {
        "auto" -> AUTO.promptName
        else -> index[code]?.promptName ?: code.uppercase()
    }

    fun isSupported(code: String): Boolean = code == "auto" || index.containsKey(code)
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
        "tr" to listOf(
            "ve", "bir", "bu", "için", "ile", "de", "da", "ne", "çok", "ben", "sen",
            "merhaba", "teşekkür", "lütfen", "günaydın", "nasılsın",
        ),
        "nl" to listOf(
            "de", "het", "een", "en", "van", "ik", "je", "niet", "dat", "met", "voor",
            "hallo", "dank", "alsjeblieft", "goedemorgen", "hoe gaat het",
        ),
        "pl" to listOf(
            "i", "w", "nie", "na", "z", "się", "jest", "to", "że", "do", "dla",
            "cześć", "dziękuję", "proszę", "dzień dobry", "jak się masz",
        ),
        "id" to listOf(
            "dan", "yang", "di", "ke", "dari", "ini", "itu", "tidak", "saya", "kamu",
            "halo", "terima kasih", "tolong", "selamat pagi", "apa kabar",
        ),
        "vi" to listOf(
            "và", "của", "là", "không", "tôi", "bạn", "có", "cho", "một", "này",
            "xin chào", "cảm ơn", "làm ơn", "chào buổi sáng",
        ),
        "sv" to listOf(
            "och", "att", "är", "det", "en", "ett", "jag", "du", "inte", "för", "med",
            "hej", "tack", "snälla", "god morgon", "hur mår du",
        ),
        "da" to listOf(
            "og", "at", "er", "det", "en", "et", "jeg", "du", "ikke", "for", "med",
            "hej", "tak", "venligst", "godmorgen", "hvordan har du det",
        ),
        "no" to listOf(
            "og", "at", "er", "det", "en", "et", "jeg", "du", "ikke", "for", "med",
            "hei", "takk", "vennligst", "god morgen", "hvordan har du det",
        ),
        "fi" to listOf(
            "ja", "on", "ei", "se", "että", "minä", "sinä", "for", "kanssa",
            "hei", "kiitos", "ole hyvä", "hyvää huomenta", "mitä kuuluu",
        ),
        "cs" to listOf(
            "a", "je", "se", "na", "to", "že", "v", "pro", "já", "ty",
            "ahoj", "děkuji", "prosím", "dobré ráno", "jak se máš",
        ),
        "ro" to listOf(
            "și", "de", "la", "în", "este", "un", "o", "nu", "eu", "tu",
            "salut", "mulțumesc", "te rog", "bună dimineața", "ce faci",
        ),
        "hu" to listOf(
            "és", "a", "az", "hogy", "nem", "van", "egy", "én", "te",
            "szia", "köszönöm", "kérem", "jó reggelt", "hogy vagy",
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
            words.forEach { raw ->
                // El texto se normaliza sin tildes; las palabras también, o "qué"/"não" nunca coinciden.
                val word = normalize(raw)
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
        val runnerUp = scored.getOrNull(1)?.second ?: 0f
        // Palabras cortas como "de", "no" o "a" existen en muchos idiomas. Si la
        // evidencia es poca o hay un empate, la confianza queda baja para que se
        // consulte al identificador de ML Kit en vez de fiarnos de la primera.
        val ambiguous = maxScore < 2f || runnerUp >= maxScore * 0.75f
        val ceiling = if (ambiguous) 0.6f else 0.95f
        return scored.map { (lang, score) ->
            Detection(lang, (0.4f + 0.55f * (score / maxScore)).coerceIn(0.4f, ceiling))
        }
    }

    fun detect(text: String): Detection = detectCandidates(text).first()

    fun detectByScript(text: String): Detection? {
        val letters = text.count { it.isLetter() }.coerceAtLeast(1)
        fun count(range: CharRange) = text.count { it in range }
        fun share(range: CharRange) = count(range).toFloat() / letters

        val kana = count('\u3040'..'\u30FF')
        val hangul = count('\uAC00'..'\uD7AF')
        val han = count('\u4E00'..'\u9FFF')
        val cyrillic = count('\u0400'..'\u04FF')
        val arabic = count('\u0600'..'\u06FF')
        val devanagari = count('\u0900'..'\u097F')
        val greek = count('\u0370'..'\u03FF')
        val hebrew = count('\u0590'..'\u05FF')
        val thai = count('\u0E00'..'\u0E7F')
        val bengali = count('\u0980'..'\u09FF')
        val tamil = count('\u0B80'..'\u0BFF')
        val telugu = count('\u0C00'..'\u0C7F')
        val gujarati = count('\u0A80'..'\u0AFF')
        val gurmukhi = count('\u0A00'..'\u0A7F')
        val sinhala = count('\u0D80'..'\u0DFF')
        val myanmar = count('\u1000'..'\u109F')
        val khmer = count('\u1780'..'\u17FF')
        val lao = count('\u0E80'..'\u0EFF')
        val ethiopic = count('\u1200'..'\u137F')
        val georgian = count('\u10A0'..'\u10FF')
        val armenian = count('\u0530'..'\u058F')

        return when {
            kana > 0 -> Detection("ja", 0.95f)
            hangul > 0 -> Detection("ko", 0.95f)
            share('\u0E00'..'\u0E7F') > 0.3f -> Detection("th", 0.95f)
            share('\u0590'..'\u05FF') > 0.3f -> Detection("he", 0.95f)
            share('\u0370'..'\u03FF') > 0.3f -> Detection("el", 0.95f)
            share('\u0980'..'\u09FF') > 0.3f -> Detection("bn", 0.95f)
            share('\u0B80'..'\u0BFF') > 0.3f -> Detection("ta", 0.95f)
            share('\u0C00'..'\u0C7F') > 0.3f -> Detection("te", 0.95f)
            share('\u0A80'..'\u0AFF') > 0.3f -> Detection("gu", 0.95f)
            share('\u0A00'..'\u0A7F') > 0.3f -> Detection("pa", 0.95f)
            share('\u0D80'..'\u0DFF') > 0.3f -> Detection("si", 0.95f)
            share('\u1000'..'\u109F') > 0.3f -> Detection("my", 0.95f)
            share('\u1780'..'\u17FF') > 0.3f -> Detection("km", 0.95f)
            share('\u0E80'..'\u0EFF') > 0.3f -> Detection("lo", 0.95f)
            share('\u1200'..'\u137F') > 0.3f -> Detection("am", 0.95f)
            share('\u10A0'..'\u10FF') > 0.3f -> Detection("ka", 0.95f)
            share('\u0530'..'\u058F') > 0.3f -> Detection("hy", 0.95f)
            han > letters / 3 -> if (share('\u4E00'..'\u9FFF') > 0.6f) Detection("zh", 0.95f) else Detection("zh", 0.9f)
            share('\u0600'..'\u06FF') > 0.3f -> when {
                text.any { it in "پچژگ" } -> Detection("fa", 0.9f)
                text.any { it in "ٹڈڑںھہ" } -> Detection("ur", 0.9f)
                else -> Detection("ar", 0.95f)
            }
            share('\u0900'..'\u097F') > 0.3f -> Detection("hi", 0.95f)
            share('\u0400'..'\u04FF') > 0.3f -> when {
                text.any { it in "іїєґ" } -> Detection("uk", 0.9f)
                text.any { it in "ђјљњћџ" } -> Detection("sr", 0.9f)
                else -> Detection("ru", 0.95f)
            }
            else -> null
        }
    }

    private fun normalize(text: String): String = java.text.Normalizer
        .normalize(text.lowercase(), java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{M}"), "")
        .replace(Regex("[¿¡]"), "")
}
