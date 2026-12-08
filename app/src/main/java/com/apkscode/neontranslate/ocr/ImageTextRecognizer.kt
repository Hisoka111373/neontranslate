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
            return latinText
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
        return best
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
}
