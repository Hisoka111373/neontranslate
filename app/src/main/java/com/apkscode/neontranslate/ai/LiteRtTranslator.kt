package com.apkscode.neontranslate.ai

import android.content.Context
import android.util.Log
import com.apkscode.neontranslate.data.Languages
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import com.google.ai.edge.litertlm.ThinkingConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File

/**
 * Traducción 100 % en el dispositivo con LiteRT-LM. El modelo se descarga una
 * sola vez y después ya no hace falta conexión.
 */
object LiteRtTranslator {

    private val mutex = Mutex()
    private var engine: Engine? = null
    private var loadedPath: String = ""

    @Synchronized
    fun currentPath(): String = loadedPath

    @Synchronized
    fun close() {
        runCatching { engine?.close() }
        engine = null
        loadedPath = ""
    }

    @Synchronized
    private fun engineFor(context: Context, file: File): Engine {
        if (engine != null && loadedPath == file.absolutePath) return engine!!
        close()
        val cache = File(context.cacheDir, "litertlm_" + file.absolutePath.hashCode()).apply { mkdirs() }
        val maxTokens = Regex("ekv(\\d+)", RegexOption.IGNORE_CASE)
            .find(file.name)?.groupValues?.get(1)?.toIntOrNull()
            ?.coerceIn(512, 4096)
            ?: 2048
        val threads = Runtime.getRuntime().availableProcessors().coerceIn(2, 6)
        val config = EngineConfig(
            modelPath = file.absolutePath,
            backend = Backend.CPU(threads),
            maxNumTokens = maxTokens,
            cacheDir = cache.absolutePath,
        )
        Log.i("NeonTranslate", "Cargando ${file.name} (tokens=$maxTokens, hilos=$threads)")
        val created = Engine(config).also { it.initialize() }
        engine = created
        loadedPath = file.absolutePath
        return created
    }

    suspend fun warmUp(context: Context, file: File) = withContext(Dispatchers.IO) {
        mutex.withLock {
            engineFor(context.applicationContext, file)
        }
    }

    suspend fun translate(
        context: Context,
        file: File,
        text: String,
        sourceCode: String,
        targetCode: String,
    ): String = withContext(Dispatchers.IO) {
        mutex.withLock {
            val target = Languages.promptName(targetCode)
            val system = if (sourceCode == "auto") {
                "Translate to $target. Detect the source language. Reply only with the translation."
            } else {
                "Translate from ${Languages.promptName(sourceCode)} to $target. Reply only with the translation."
            }
            val engine = try {
                engineFor(context, file)
            } catch (t: Throwable) {
                throw IllegalStateException("No pude cargar el modelo: ${describe(t)}", t)
            }

            val chunks = chunk(text)
            val pieces = chunks.map { part ->
                val maxOut = (part.length + 32).coerceIn(64, 384)
                val config = ConversationConfig(
                    systemInstruction = Contents.of(system),
                    initialMessages = emptyList(),
                    samplerConfig = SamplerConfig(
                        topK = 1,
                        topP = 1.0,
                        temperature = 0.1,
                        seed = 42,
                    ),
                    maxOutputToken = maxOut,
                    thinkingConfig = ThinkingConfig(false),
                )
                val raw = withTimeout(120_000) {
                    engine.createConversation(config).use { conversation ->
                        val reply = conversation.sendMessage(part)
                        reply.contents.contents
                            .filterIsInstance<Content.Text>()
                            .joinToString("") { it.text }
                            .trim()
                    }
                }
                clean(raw, part, sourceCode, targetCode)
                    ?: throw IllegalStateException(
                        "El modelo no devolvió una traducción clara. Prueba otro modelo o el modo EN LÍNEA.",
                    )
            }
            pieces.joinToString(" ").trim()
        }
    }

    private fun chunk(text: String): List<String> {
        if (text.length <= 600) return listOf(text)
        val sentences = text.split(Regex("(?<=[.!?。！？\\n])\\s+")).filter { it.isNotBlank() }
        val result = mutableListOf<String>()
        var current = StringBuilder()
        for (sentence in sentences) {
            if (current.isNotEmpty() && current.length + sentence.length > 600) {
                result.add(current.toString().trim())
                current = StringBuilder()
            }
            if (sentence.length > 600) {
                if (current.isNotEmpty()) {
                    result.add(current.toString().trim())
                    current = StringBuilder()
                }
                sentence.chunked(600).forEach { result.add(it) }
            } else {
                if (current.isNotEmpty()) current.append(' ')
                current.append(sentence)
            }
        }
        if (current.isNotEmpty()) result.add(current.toString().trim())
        return result.ifEmpty { listOf(text) }
    }

    private fun clean(raw: String, input: String, source: String, target: String): String? {
        var value = raw.trim()
        value = value.replace(Regex("(?s)<\\|[^|]*\\|>"), " ")
        value = value.replace(Regex("(?s)<start_of_turn>.*?<end_of_turn>"), " ")
        value = value.replace(Regex("(?im)^(assistant|model|user)\\s*[:>]\\s*"), "")
        value = value.replace(Regex("(?im)^\\s*translation\\s*[:>].*$"), { it.value.substringAfter(':').trim() })

        val bold = Regex("\\*\\*(.+?)\\*\\*", RegexOption.DOT_MATCHES_ALL)
            .findAll(value)
            .map { it.groupValues[1].trim() }
            .lastOrNull { it.isNotBlank() }
        if (bold != null) value = bold

        val markers = listOf(
            "the translation is:",
            "the translation:",
            "translation:",
            "traducción:",
            "traduccion:",
            "here is the translation:",
            "aquí está la traducción:",
            "the most common and natural translation is:",
            "the most common and direct translation is:",
            "the most common translation is:",
            "the most direct translation is:",
        )
        val lower = value.lowercase()
        for (marker in markers) {
            val index = lower.indexOf(marker)
            if (index >= 0) {
                value = value.substring(index + marker.length)
                break
            }
        }

        value = value
            .replace(Regex("^\\s*[-*•\\d.]+\\s*"), "")
            .replace(Regex("\\s*\\([^)]*[A-Za-z][^)]*\\)\\s*$"), "")
            .trim()
            .trim('"', '\'', '*', '`', ' ', '\n')

        if (value.isBlank()) return null
        if (value.equals(input.trim(), ignoreCase = true) && source != target) return null
        if (value.length > input.length * 6 + 80) {
            value = value.take(input.length * 6 + 80).trim()
        }
        return value
    }

    private fun describe(t: Throwable): String {
        val parts = ArrayList<String>(3)
        var current: Throwable? = t
        var guard = 0
        while (current != null && guard < 3) {
            val message = current.message?.take(200)
            parts.add(
                if (message.isNullOrBlank()) current.javaClass.simpleName
                else "${current.javaClass.simpleName}: $message",
            )
            current = current.cause
            guard++
        }
        return parts.joinToString(" <- ")
    }
}
