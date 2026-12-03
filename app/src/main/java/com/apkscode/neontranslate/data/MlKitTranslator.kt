package com.apkscode.neontranslate.data

import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Traducción offline de Google ML Kit: 50+ idiomas, modelos de ~30 MB por
 * idioma y ejecución local. Los modelos se descargan con los servicios de
 * Google; si el dispositivo no los tiene, el motor sigue con LiteRT-LM.
 */
object MlKitTranslator {

    private val languageIdentifier by lazy { LanguageIdentification.getClient() }
    private val translators = HashMap<String, Translator>()
    private val translateLock = Mutex()

    fun supports(code: String): Boolean =
        code != "auto" && TranslateLanguage.fromLanguageTag(code) != null

    suspend fun identify(text: String): String? {
        val result = try {
            withTimeoutOrNull(8_000) { languageIdentifier.identifyLanguage(text).await() }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        return result?.takeIf { it.isNotBlank() && it != "und" }
    }

    suspend fun translate(
        text: String,
        source: String,
        target: String,
        allowDownload: Boolean,
    ): String? {
        val sourceLanguage = TranslateLanguage.fromLanguageTag(source) ?: return null
        val targetLanguage = TranslateLanguage.fromLanguageTag(target) ?: return null
        if (sourceLanguage == targetLanguage) return text

        val key = "$sourceLanguage>$targetLanguage"
        val translator = translateLock.withLock {
            translators[key] ?: runCatching {
                Translation.getClient(
                    TranslatorOptions.Builder()
                        .setSourceLanguage(sourceLanguage)
                        .setTargetLanguage(targetLanguage)
                        .build(),
                )
            }.getOrNull()?.also { translators[key] = it }
        } ?: return null

        return try {
            if (allowDownload) {
                try {
                    withTimeoutOrNull(40_000) {
                        translator.downloadModelIfNeeded(DownloadConditions.Builder().build()).await()
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                }
            }
            val translated = try {
                withTimeoutOrNull(45_000) { translator.translate(text).await() }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            translated?.takeIf { it.isNotBlank() }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    fun closeAll() {
        translators.values.forEach { runCatching { it.close() } }
        translators.clear()
    }

    private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { continuation ->
        addOnSuccessListener { value ->
            if (continuation.isActive) continuation.resume(value)
        }
        addOnFailureListener { error ->
            if (continuation.isActive) continuation.resumeWithException(error)
        }
        addOnCanceledListener {
            continuation.cancel()
        }
    }
}
