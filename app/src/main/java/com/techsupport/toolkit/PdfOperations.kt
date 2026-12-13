package com.techsupport.toolkit

import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

internal val pdfOperations = mapOf(
    1 to FileOperation.PdfMerge, 2 to FileOperation.PdfSplit, 6 to FileOperation.PdfRotate,
    7 to FileOperation.PdfExtract, 8 to FileOperation.PdfReorder, 9 to FileOperation.PdfProtect,
    10 to FileOperation.PdfUnlock, 12 to FileOperation.PdfMetadata, 14 to FileOperation.PdfDelete,
    15 to FileOperation.PdfText, 19 to FileOperation.PdfTxt
)

internal val pdfOperationTools = listOf(
    Triple(1,"PDF Merge","पीडीएफ जोड़ें"),
    Triple(2,"PDF Split","पीडीएफ विभाजित करें"),
    Triple(6,"PDF Rotate","पीडीएफ घुमाएँ"),
    Triple(7,"PDF Page Extractor","पीडीएफ पृष्ठ निकालें"),
    Triple(8,"PDF Page Reorder","पीडीएफ पृष्ठ क्रम बदलें"),
    Triple(9,"PDF Password Protection","पीडीएफ पासवर्ड सुरक्षा"),
    Triple(10,"PDF Unlock Using Correct Password","सही पासवर्ड से पीडीएफ खोलें"),
    Triple(12,"PDF Metadata Editor","पीडीएफ मेटाडेटा संपादक"),
    Triple(14,"PDF Page Delete","पीडीएफ पृष्ठ हटाएँ"),
    Triple(15,"PDF Text Extractor","पीडीएफ पाठ निकालें"),
    Triple(19,"PDF to TXT","पीडीएफ से TXT")
).map { (id,en,hi) -> Tool(id,en,hi,Category.PDF,emptyList(),FileSpec.Operations,null) }

internal fun pageNumbers(raw: String, count: Int): List<Int> {
    require(raw.isNotBlank() && raw.length <= 2048) { "Enter page numbers or ranges, such as 3,1-2." }
    val pages = raw.split(',').flatMap { part ->
        val pieces = part.trim().split('-')
        require(pieces.size in 1..2)
        val first = pieces[0].trim().toInt()
        val last = pieces.last().trim().toInt()
        require(first in 1..count && last in first..count) { "A range is outside the document." }
        (first..last).map { it - 1 }
    }
    require(pages.distinct().size == pages.size) { "Each page may be selected once." }
    return pages
}

internal fun performPdfOperation(
    mode: FileOperation, inputs: List<FileInput>, target: File?, argument: String,
    resourceDir: File, checkpoint: ()->Unit, progress: (Int)->Unit
): OperationResult {
    require(inputs.size in mode.min..mode.max)
    val maxInput = 64L * 1024 * 1024
    var scanned = 0L
    fun load(input: FileInput, password: String = ""): PDDocument = input.open().use { original ->
        val limit = object : java.io.FilterInputStream(original) {
            private fun count(bytes:Int) {
                checkpoint()
                if (bytes > 0) scanned += bytes
                require(scanned <= maxInput) { "PDF inputs exceed 64 MiB." }
            }
            override fun read(): Int = super.read().also { count(if(it >= 0) 1 else 0) }
            override fun read(bytes: ByteArray, offset: Int, length: Int): Int = super.read(bytes,offset,length).also(::count)
        }
        PDDocument.load(limit,password,MemoryUsageSetting.setupMixed(8L*1024*1024).setTempDir(resourceDir))
    }

    fun copyPages(source: PDDocument, pages: List<Int>, output: java.io.OutputStream) {
        PDDocument(MemoryUsageSetting.setupMixed(8L*1024*1024).setTempDir(resourceDir)).use { result ->
            pages.forEach { index ->
                checkpoint()
                val original = source.getPage(index)
                val imported = result.importPage(original)
                imported.resources = original.resources
            }
            result.save(output)
        }
    }

    try {
        if (mode == FileOperation.PdfMerge) {
            val output = requireNotNull(target)
            return PDDocument(MemoryUsageSetting.setupMixed(8L*1024*1024).setTempDir(resourceDir)).use { destination ->
                val merger = PDFMergerUtility()
                inputs.forEachIndexed { index, input ->
                    load(input).use { source ->
                        require(!source.isEncrypted)
                        require(destination.numberOfPages + source.numberOfPages <= 500)
                        merger.appendDocument(destination,source)
                    }
                    progress(index+1)
                }
                checkpoint()
                destination.save(output)
                OperationResult("${destination.numberOfPages} pages · ${output.length()} bytes",output)
            }
        }

        val password = if (mode == FileOperation.PdfUnlock) argument else ""
        return load(inputs.single(),password).use { source ->
            val count = source.numberOfPages
            require(count in 1..500) { "Use a PDF with 1–500 pages." }
            if (mode in setOf(FileOperation.PdfText,FileOperation.PdfTxt)) {
                require(source.currentAccessPermission.canExtractContent()) { "This PDF does not allow text extraction." }
                val text = PDFTextStripper().getText(source).trimEnd()
                require(text.length <= 1_000_000) { "Text exceeds the export limit." }
                require(text.isNotBlank()) { "This PDF has no selectable text. Image-based pages require OCR." }
                if (mode == FileOperation.PdfText) return@use OperationResult(text)
                val output = requireNotNull(target)
                output.writeText(text)
                return@use OperationResult("${text.length} characters · ${output.length()} bytes\n\n${text.take(1000)}",output)
            }
            val output = requireNotNull(target)
            require(!source.isEncrypted || mode == FileOperation.PdfUnlock)
            when (mode) {
                FileOperation.PdfSplit -> {
                    require(count <= 100) { "Split supports up to 100 pages." }
                    ZipOutputStream(output.outputStream().buffered()).use { zip ->
                        repeat(count) { index ->
                            checkpoint()
                            val temp = File.createTempFile("tst-pdf-page-", ".pdf", resourceDir)
                            try {
                                temp.outputStream().use { copyPages(source,listOf(index),it) }
                                zip.putNextEntry(ZipEntry("page-${index+1}.pdf"))
                                temp.inputStream().use { it.copyTo(zip) }
                                zip.closeEntry()
                            } finally { temp.delete() }
                        }
                    }
                }
                FileOperation.PdfExtract, FileOperation.PdfReorder, FileOperation.PdfDelete -> {
                    val requested = pageNumbers(argument,count)
                    val pages = when (mode) {
                        FileOperation.PdfDelete -> (0 until count).filterNot(requested.toSet()::contains)
                        FileOperation.PdfReorder -> requested.also { require(it.size == count) { "List every page exactly once to reorder." } }
                        else -> requested
                    }
                    require(pages.isNotEmpty()) { "Keep at least one page." }
                    output.outputStream().use { copyPages(source,pages,it) }
                }
                FileOperation.PdfRotate -> {
                    val angle = argument.trim().toInt()
                    require(angle in setOf(90,180,270)) { "Choose 90, 180 or 270 degrees." }
                    source.pages.forEach { page -> checkpoint(); page.rotation = (page.rotation + angle) % 360 }
                    source.save(output)
                }
                FileOperation.PdfProtect -> {
                    require(argument.toByteArray().size in 8..100) { "Use a password from 8 to 100 UTF-8 bytes." }
                    val policy = StandardProtectionPolicy(argument,argument,AccessPermission()).apply {
                        encryptionKeyLength = 256
                    }
                    source.protect(policy)
                    source.save(output)
                }
                FileOperation.PdfUnlock -> {
                    require(source.isEncrypted && source.currentAccessPermission.isOwnerPermission) { "This PDF requires the owner password to remove its protection." }
                    source.isAllSecurityToBeRemoved = true
                    source.save(output)
                }
                FileOperation.PdfMetadata -> {
                    val fields = argument.split('\n')
                    require(fields.size == 3) { "Enter title, author and subject on separate lines." }
                    source.documentInformation.apply { title=fields[0];author=fields[1];subject=fields[2] }
                    source.save(output)
                }
                else -> error("Unsupported PDF operation")
            }
            checkpoint()
            progress(1)
            OperationResult("${output.length()} output bytes · ${mode.extension?.uppercase()}",output)
        }
    } catch (failure: Exception) {
        target?.delete()
        throw failure
    }
}
