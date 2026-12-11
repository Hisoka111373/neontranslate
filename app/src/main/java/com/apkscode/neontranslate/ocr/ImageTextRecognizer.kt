package com.apkscode.neontranslate.ocr

import android.content.Context
import android.net.Uri
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

object ImageTextRecognizer {

    suspend fun recognize(context: Context, uri: Uri): String {
        val image = InputImage.fromFilePath(context, uri)

        val latin = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val latinText = recognizerText(latin, image)
        if (latinText.letterCount() >= 3 && latinText.latinRatio() >= 0.6f) {
            latin.close()
            return reflow(latinText)
        }

        val clients = listOf(
            latin,
            TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build()),
            TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build()),
            TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build()),
            TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build()),
        )
        var best = latinText
        for (client in clients.drop(1)) {
            val text = recognizerText(client, image)
            if (text.letterCount() > best.letterCount()) best = text
        }
        clients.forEach { runCatching { it.close() } }
        return reflow(best)
    }

    private suspend fun recognizerText(recognizer: TextRecognizer, image: InputImage): String =
        runCatching { recognizer.process(image).awaitResult().text.trim() }.getOrDefault("")

    private suspend fun <T> Task<T>.awaitResult(): T =
        suspendCancellableCoroutine { continuation ->
            addOnSuccessListener { result -> continuation.resume(result) }
            addOnFailureListener { error -> continuation.resumeWithException(error) }
            addOnCanceledListener { continuation.cancel() }
        }

    private fun String.letterCount(): Int = count { it.isLetter() }

    private fun String.latinRatio(): Float {
        val letters = letterCount()
        if (letters == 0) return 0f
        val latin = count {
            it in 'a'..'z' || it in 'A'..'Z' ||
                it in '\u00C0'..'\u00FF'
        }
        return latin.toFloat() / letters
    }

    private val sentenceEnd = charArrayOf('.', '!', '?', ':', ';', '。', '！', '？', '…', ')', '」', '”')
    private val bullet = Regex("^([-•*·▪●]|\\d{1,2}[.)])\\s")

    private fun isCjk(c: Char): Boolean =
        c in '\u3040'..'\u30FF' || c in '\u4E00'..'\u9FFF' || c in '\uAC00'..'\uD7AF'

    /**
     * El OCR devuelve un salto de línea por cada renglón de la imagen. Traducir renglón por
     * renglón rompe las frases ("la casa / es grande"), así que se unen los renglones de
     * un mismo párrafo, se reparan las palabras partidas con guion y se respetan listas
     * y párrafos.
     */
    internal fun reflow(raw: String): String {
        val lines = raw.replace("\r", "").split("\n").map { it.trim() }
        val out = StringBuilder()
        var prev: String? = null
        for (line in lines) {
            if (line.isEmpty()) {
                if (out.isNotEmpty() && !out.endsWith("\n\n")) out.append("\n\n")
                prev = null
                continue
            }
            val before = prev
            if (before != null) {
                val wrapped = before.length >= 20 &&
                    before.last() !in sentenceEnd &&
                    !bullet.containsMatchIn(line)
                when {
                    wrapped && before.endsWith("-") && before.length > 1 &&
                        before[before.length - 2].isLetter() && line.first().isLowerCase() -> {
                        out.setLength(out.length - 1)
                    }
                    wrapped && (isCjk(before.last()) || isCjk(line.first())) -> Unit
                    wrapped -> out.append(' ')
                    else -> out.append('\n')
                }
            }
            out.append(line)
            prev = line
        }
        return out.toString().trim()
    }
}
