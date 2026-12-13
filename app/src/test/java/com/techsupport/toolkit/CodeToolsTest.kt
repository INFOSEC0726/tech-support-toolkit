package com.techsupport.toolkit

import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import org.junit.Assert.*
import org.junit.Test

class CodeToolsTest {
    private fun roundTrip(id:Int, payload:String) {
        val encoded=generateCode(id,payload)
        val pixels=IntArray(encoded.width*encoded.height) {
            if(encoded[it%encoded.width,it/encoded.width]) 0xff000000.toInt() else 0xffffffff.toInt()
        }
        val source=RGBLuminanceSource(encoded.width,encoded.height,pixels)
        assertEquals(payload,MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(source))).text)
    }
    @Test fun qrRoundTrip() {
        roundTrip(141,"नमस्ते https://example.org")
        assertThrows(IllegalArgumentException::class.java) { generateCode(141,"") }
    }
    @Test fun barcodeRoundTrip() {
        roundTrip(143,"TST-2026-1234")
        assertThrows(IllegalArgumentException::class.java) { generateCode(143,"हिन्दी") }
    }
}
