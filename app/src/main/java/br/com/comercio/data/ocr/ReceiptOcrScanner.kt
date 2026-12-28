package br.com.comercio.data.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.Closeable
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

class ReceiptOcrException(message: String, cause: Throwable? = null) : Exception(message, cause)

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
        val inputImage = try {
            InputImage.fromBitmap(bitmap, 0)
        } catch (oom: OutOfMemoryError) {
            throw ReceiptOcrException(IMAGE_TOO_LARGE_MESSAGE, oom)
        }
        return processImage(inputImage, bitmapToRecycle = null)
    }

    override suspend fun recognizeText(uri: Uri): String {
        val (bitmap, rotationDegrees) = withContext(Dispatchers.IO) {
            decodeBoundedBitmap(uri)
        }
        val inputImage = try {
            InputImage.fromBitmap(bitmap, rotationDegrees)
        } catch (oom: OutOfMemoryError) {
            bitmap.recycle()
            throw ReceiptOcrException(IMAGE_TOO_LARGE_MESSAGE, oom)
        } catch (throwable: Throwable) {
            bitmap.recycle()
            throw throwable
        }
        return processImage(inputImage, bitmapToRecycle = bitmap)
    }

    private fun decodeBoundedBitmap(uri: Uri): Pair<Bitmap, Int> {
        val resolver = context.applicationContext.contentResolver
        val boundsOptions = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOptions)
        } ?: throw IOException("Não foi possível abrir a imagem selecionada.")

        if (boundsOptions.outWidth <= 0 || boundsOptions.outHeight <= 0) {
            throw IOException("Não foi possível decodificar a imagem selecionada.")
        }

        val sampleSize = calculateInSampleSize(
            width = boundsOptions.outWidth,
            height = boundsOptions.outHeight,
            maxDimensionPx = MAX_IMAGE_DIMENSION_PX
        )
        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }

        val bitmap = try {
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            }
        } catch (oom: OutOfMemoryError) {
            throw ReceiptOcrException(IMAGE_TOO_LARGE_MESSAGE, oom)
        } ?: throw IOException("Não foi possível decodificar a imagem selecionada.")

        val rotationDegrees = readRotationDegrees(uri)
        return bitmap to rotationDegrees
    }

    private fun readRotationDegrees(uri: Uri): Int = try {
        context.applicationContext.contentResolver.openInputStream(uri)?.use { stream ->
            when (
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            ) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        } ?: 0
    } catch (_: IOException) {
        0
    }

    private suspend fun processImage(
        inputImage: InputImage,
        bitmapToRecycle: Bitmap?
    ): String {
        val client = try {
            getOrCreateRecognizer()
        } catch (throwable: Throwable) {
            bitmapToRecycle?.recycle()
            throw throwable
        }
        return suspendCancellableCoroutine { continuation ->
            try {
                client.process(inputImage)
                    .addOnSuccessListener { visionText ->
                        bitmapToRecycle?.recycle()
                        if (continuation.isActive) {
                            continuation.resume(visionText.text)
                        }
                    }
                    .addOnFailureListener { exception ->
                        bitmapToRecycle?.recycle()
                        if (continuation.isActive) {
                            continuation.resumeWithException(exception)
                        }
                    }
                    .addOnCanceledListener {
                        bitmapToRecycle?.recycle()
                        if (continuation.isActive) {
                            continuation.cancel()
                        }
                    }
            } catch (oom: OutOfMemoryError) {
                bitmapToRecycle?.recycle()
                if (continuation.isActive) {
                    continuation.resumeWithException(
                        ReceiptOcrException(IMAGE_TOO_LARGE_MESSAGE, oom)
                    )
                }
            } catch (throwable: Throwable) {
                bitmapToRecycle?.recycle()
                if (continuation.isActive) {
                    continuation.resumeWithException(throwable)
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

    companion object {
        internal const val MAX_IMAGE_DIMENSION_PX = 2048
        internal const val IMAGE_TOO_LARGE_MESSAGE =
            "A imagem é grande demais para leitura. Tente uma foto menor ou recortada."

        internal fun calculateInSampleSize(
            width: Int,
            height: Int,
            maxDimensionPx: Int = MAX_IMAGE_DIMENSION_PX
        ): Int {
            if (width <= 0 || height <= 0 || maxDimensionPx <= 0) return 1
            var inSampleSize = 1
            val largestSide = maxOf(width, height)
            while (largestSide / inSampleSize > maxDimensionPx) {
                inSampleSize *= 2
            }
            return inSampleSize
        }
    }
}