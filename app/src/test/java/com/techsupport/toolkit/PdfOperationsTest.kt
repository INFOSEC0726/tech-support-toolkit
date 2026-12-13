package com.techsupport.toolkit

import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipFile
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PdfOperationsTest {
    @get:Rule val temp = TemporaryFolder()
    private fun fixture(): ByteArray = ByteArrayOutputStream().apply {
        PDDocument().use { pdf ->
            listOf(200f,300f,400f).forEach { width -> pdf.addPage(PDPage(PDRectangle(width,500f))) }
            pdf.save(this)
        }
    }.toByteArray()
    private fun source(bytes: ByteArray) = FileInput("source.pdf","application/pdf",bytes.size.toLong()) { bytes.inputStream() }
    private fun run(mode: FileOperation, bytes: ByteArray, argument: String = "", repeat: Int = 1): File {
        val output = temp.newFile()
        performPdfOperation(mode,List(repeat) { source(bytes) },output,argument,temp.root,{}, {})
        return output
    }
    private fun widths(file: File) = PDDocument.load(file).use { pdf -> pdf.pages.map { it.mediaBox.width } }

    @Test fun mergeAndSplitHaveUsableOutput() {
        val input = fixture()
        assertEquals(listOf(200f,300f,400f,200f,300f,400f),widths(run(FileOperation.PdfMerge,input,repeat=2)))
        ZipFile(run(FileOperation.PdfSplit,input)).use { zip ->
            assertEquals(3,zip.size())
            zip.getInputStream(zip.getEntry("page-2.pdf")).use { data ->
                PDDocument.load(data).use { page -> assertEquals(300f,page.getPage(0).mediaBox.width,0f) }
            }
        }
    }

    @Test fun pageEditsAndMetadataRoundTrip() {
        val input = fixture()
        assertEquals(listOf(400f,200f),widths(run(FileOperation.PdfExtract,input,"3,1")))
        assertEquals(listOf(400f,200f,300f),widths(run(FileOperation.PdfReorder,input,"3,1-2")))
        assertEquals(listOf(200f,400f),widths(run(FileOperation.PdfDelete,input,"2")))
        PDDocument.load(run(FileOperation.PdfRotate,input,"90")).use { assertEquals(90,it.getPage(0).rotation) }
        PDDocument.load(run(FileOperation.PdfMetadata,input,"Toolkit\nTECH SUPPORT\nSample")).use {
            assertEquals("TECH SUPPORT",it.documentInformation.author)
        }
        assertThrows(IllegalArgumentException::class.java) { run(FileOperation.PdfExtract,input,"4") }
        assertThrows(IllegalArgumentException::class.java) { run(FileOperation.PdfReorder,input,"1,3") }
        assertThrows(IllegalArgumentException::class.java) { run(FileOperation.PdfDelete,input,"1-3") }
        assertThrows(IllegalArgumentException::class.java) { run(FileOperation.PdfRotate,input,"45") }
        assertThrows(IllegalArgumentException::class.java) { run(FileOperation.PdfMetadata,input,"just a title") }
    }

    @Test fun ownerPasswordProtectsAndUnlocks() {
        val password = "synthetic-owner"
        val input = fixture()
        val protected = run(FileOperation.PdfProtect,input,password)
        assertThrows(com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException::class.java) { PDDocument.load(protected,"wrong").close() }
        PDDocument.load(protected,password).use { assertTrue(it.isEncrypted) }
        val unlocked = run(FileOperation.PdfUnlock,protected.readBytes(),password)
        PDDocument.load(unlocked).use { assertFalse(it.isEncrypted); assertEquals(3,it.numberOfPages) }
    }

    @Test fun pageRangesValidateOrderingAndDuplicates() {
        assertEquals(listOf(2,0,1),pageNumbers("3,1-2",3))
        assertThrows(IllegalArgumentException::class.java) { pageNumbers("1,1",3) }
        assertThrows(IllegalArgumentException::class.java) { pageNumbers("2-1",3) }
        assertThrows(IllegalArgumentException::class.java) { pageNumbers("0",3) }
    }
}
