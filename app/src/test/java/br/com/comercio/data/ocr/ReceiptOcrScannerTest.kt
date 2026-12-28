package br.com.comercio.data.ocr

import org.junit.Assert.assertEquals
import org.junit.Test

class ReceiptOcrScannerTest {

    @Test
    fun calculateInSampleSizeBoundsLargestSideToMaxDimension() {
        assertEquals(1, ReceiptOcrScanner.calculateInSampleSize(1920, 1080))
        assertEquals(1, ReceiptOcrScanner.calculateInSampleSize(2048, 1536))
        assertEquals(2, ReceiptOcrScanner.calculateInSampleSize(4096, 3072))
        assertEquals(4, ReceiptOcrScanner.calculateInSampleSize(5000, 3000))
        assertEquals(1, ReceiptOcrScanner.calculateInSampleSize(0, 0))
    }
}