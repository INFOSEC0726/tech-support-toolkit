package com.techsupport.toolkit
import androidx.test.platform.app.InstrumentationRegistry
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import java.io.ByteArrayOutputStream
import java.io.File
import org.junit.Assert.*
import org.junit.Test

class PdfTextDeviceTest {
    @Test fun extractsTextAndWritesUtf8() {
        val cache=InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
        PDFBoxResourceLoader.init(InstrumentationRegistry.getInstrumentation().targetContext)
        val bytes=ByteArrayOutputStream().apply {
            PDDocument().use { doc ->
                val page=PDPage()
                doc.addPage(page)
                PDPageContentStream(doc,page).use { stream ->
                    stream.beginText()
                    stream.setFont(PDType1Font.HELVETICA,16f)
                    stream.newLineAtOffset(50f,700f)
                    stream.showText("Toolkit PDF fixture")
                    stream.endText()
                }
                doc.save(this)
            }
        }.toByteArray()
        val input=listOf(FileInput("fixture.pdf","application/pdf",bytes.size.toLong()) { bytes.inputStream() })
        val output=File.createTempFile("pdf-text-", ".txt",cache)
        try {
            assertEquals("Toolkit PDF fixture",performPdfOperation(FileOperation.PdfText,input,null,"",cache,{},{}).summary)
            performPdfOperation(FileOperation.PdfTxt,input,output,"",cache,{}, {})
            assertEquals("Toolkit PDF fixture",output.readText(Charsets.UTF_8))
        } finally { output.delete() }
    }
}
