package com.techsupport.toolkit

import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import com.google.zxing.RGBLuminanceSource
import org.junit.Assert.*
import org.junit.Test

class ScannerDecoderTest {
    private fun fixture(format:BarcodeFormat,payload:String):RGBLuminanceSource {
        val pixels=MultiFormatWriter().encode(payload,format,400,220)
        val rgb=IntArray(pixels.width*pixels.height) { n -> if(pixels[n%pixels.width,n/pixels.width]) 0xff000000.toInt() else -1 }
        return RGBLuminanceSource(pixels.width,pixels.height,rgb)
    }

    @Test fun qrOnlyDecodesQrAndIgnoresBarcode() {
        assertEquals("https://example.invalid/toolkit",decodeSymbol(true,fixture(BarcodeFormat.QR_CODE,"https://example.invalid/toolkit"))?.text)
        assertNull(decodeSymbol(true,fixture(BarcodeFormat.CODE_128,"TEST-123")))
    }
    @Test fun multiFormatDecodesScannableSymbols() {
        val inputs=mapOf(BarcodeFormat.QR_CODE to "QR",
            BarcodeFormat.EAN_13 to "5901234123457",BarcodeFormat.EAN_8 to "96385074",
            BarcodeFormat.UPC_A to "036000291452",BarcodeFormat.CODE_128 to "Toolkit",
            BarcodeFormat.CODE_39 to "TOOLKIT",BarcodeFormat.DATA_MATRIX to "Data Matrix")
        inputs.forEach { (format,text)->
            // Data Matrix needs a quiet zone around its rendered symbol.
            val source=if(format==BarcodeFormat.DATA_MATRIX) {
                val raw=MultiFormatWriter().encode(text,format,0,0)
                val w=(raw.width+4)*8
                val h=(raw.height+4)*8
                RGBLuminanceSource(w,h,IntArray(w*h) { n ->
                    val x=n%w/8-2
                    val y=n/w/8-2
                    if(x in 0 until raw.width && y in 0 until raw.height && raw[x,y]) 0xff000000.toInt() else -1
                })
            } else fixture(format,text)
            assertEquals(format.name,text,decodeSymbol(false,source)?.text)
        }
    }
}
