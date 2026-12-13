package com.techsupport.toolkit

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.common.BitMatrix

internal val codeTools = listOf(
    Tool(141,"QR Code Generator","क्यूआर कोड जनरेटर",Category.Utility,listOf(Field("Text or URL","पाठ या URL"))) {
        generateCode(141,it[0]); it[0]
    },
    Tool(143,"Barcode Generator","बारकोड जनरेटर",Category.Utility,listOf(Field("CODE 128 payload (ASCII)","CODE 128 पाठ (ASCII)"))) {
        generateCode(143,it[0]); it[0]
    }
)

internal fun generateCode(id: Int, value: String): BitMatrix {
    val format=when(id) {
        141 -> { require(value.toByteArray().size in 1..1000); BarcodeFormat.QR_CODE }
        143 -> { require(value.length in 1..80 && value.all { it in ' '..'~' }); BarcodeFormat.CODE_128 }
        else -> error("Unknown code format.")
    }
    return MultiFormatWriter().encode(value,format,640,if(id==141) 640 else 220,mapOf(EncodeHintType.CHARACTER_SET to "UTF-8"))
}
