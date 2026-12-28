package br.com.comercio.data.ocr

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.Closeable
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

interface ReceiptTextScanner : Closeable {
    suspend fun recognizeText(bitmap: Bitmap): String
    suspend fun recognizeText(uri: Uri): String
    override fun close() {}
}

class ReceiptOcrScanner(
    private val context: Context,
    private val recognizerProvider: () -> TextRecognizer = {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }
) : ReceiptTextScanner {

    private val lock = Any()
    private var recognizer: TextRecognizer? = null

    override suspend fun recognizeText(bitmap: Bitmap): String {
        val inputImage = InputImage.fromBitmap(bitmap, 0)
        return processImage(inputImage)
    }

    override suspend fun recognizeText(uri: Uri): String {
        val inputImage = withContext(Dispatchers.IO) {
            InputImage.fromFilePath(context.applicationContext, uri)
        }
        return processImage(inputImage)
    }

    private suspend fun processImage(inputImage: InputImage): String {
        val client = getOrCreateRecognizer()
        return suspendCancellableCoroutine { continuation ->
            client.process(inputImage)
                .addOnSuccessListener { visionText ->
                    if (continuation.isActive) {
                        continuation.resume(visionText.text)
                    }
                }
                .addOnFailureListener { exception ->
                    if (continuation.isActive) {
                        continuation.resumeWithException(exception)
                    }
                }
                .addOnCanceledListener {
                    if (continuation.isActive) {
                        continuation.cancel()
                    }
                }
        }
    }

    private fun getOrCreateRecognizer(): TextRecognizer = synchronized(lock) {
        recognizer ?: recognizerProvider().also { recognizer = it }
    }

    override fun close() {
        val current = synchronized(lock) {
            val existing = recognizer
            recognizer = null
            existing
        }
        runCatching { current?.close() }
    }
}
