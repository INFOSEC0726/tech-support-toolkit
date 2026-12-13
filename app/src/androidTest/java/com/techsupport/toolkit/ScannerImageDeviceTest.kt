package com.techsupport.toolkit

import android.graphics.Bitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayOutputStream

class ScannerImageDeviceTest {
    @Test
    fun decodesPngThroughTheImagePickerProcessor() {
        val qrText = "https://example.invalid/toolkit-fixture"
        val qr = png(BarcodeFormat.QR_CODE, qrText)
        val barcode = png(BarcodeFormat.CODE_128, "TOOLKIT-123")
        assertEquals(qrText, decodeSelectedCodeImage(true) { qr.inputStream() }?.text)
        assertEquals("TOOLKIT-123", decodeSelectedCodeImage(false) { barcode.inputStream() }?.text)
        assertNull(decodeSelectedCodeImage(true) { barcode.inputStream() })
    }

    private fun png(format: BarcodeFormat, text: String): ByteArray {
        val matrix = MultiFormatWriter().encode(text, format, 400, 256)
        val pixels = IntArray(matrix.width * matrix.height) { index ->
            if (matrix[index % matrix.width, index / matrix.width]) android.graphics.Color.BLACK
            else android.graphics.Color.WHITE
        }
        val bitmap = Bitmap.createBitmap(pixels, matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
        return try {
            ByteArrayOutputStream().use { output ->
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
                output.toByteArray()
            }
        } finally {
            bitmap.recycle()
        }
    }
}
