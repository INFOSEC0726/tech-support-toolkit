package com.techsupport.toolkit

import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.zip.GZIPOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

internal data class FileInput(
    val name: String,
    val mime: String?,
    val length: Long?,
    val open: () -> InputStream
)

internal enum class FileOperation(val min: Int, val max: Int, val extension: String? = null, val mime: String? = null) {
    Zip(1, 50, "zip", "application/zip"),
    Gzip(1, 1, "gz", "application/gzip"),
    Duplicates(2, 50),
    Extension(1, 1),
    Size(1, 50),
    Metadata(1, 1),
    SplitParts(1,1,"zip","application/zip"),
    JoinParts(1,1,"bin","application/octet-stream"),
    Compare(2, 2),
    Integrity(1, 1),
    Encrypt(1,1,"tstk","application/octet-stream"),
    Decrypt(1,1,"bin","application/octet-stream"),
    PdfMerge(2, 20, "pdf", "application/pdf"),
    PdfSplit(1, 1, "zip", "application/zip"),
    PdfRotate(1, 1, "pdf", "application/pdf"),
    PdfExtract(1, 1, "pdf", "application/pdf"),
    PdfReorder(1, 1, "pdf", "application/pdf"),
    PdfProtect(1, 1, "pdf", "application/pdf"),
    PdfUnlock(1, 1, "pdf", "application/pdf"),
    PdfMetadata(1, 1, "pdf", "application/pdf"),
    PdfDelete(1, 1, "pdf", "application/pdf"),
    PdfText(1, 1),
    PdfTxt(1, 1, "txt", "text/plain"),
    VideoTrim(1, 1, "mp4", "video/mp4"),
    AudioFromVideo(1, 1, "m4a", "audio/mp4"),
    AudioTrim(1, 1, "m4a", "audio/mp4"),
    MuteVideo(1, 1, "mp4", "video/mp4")
}

internal val fileOperations = mapOf(
    56 to FileOperation.Zip, 58 to FileOperation.Gzip, 59 to FileOperation.Duplicates,
    62 to FileOperation.Extension, 63 to FileOperation.Size, 66 to FileOperation.SplitParts, 67 to FileOperation.JoinParts, 68 to FileOperation.Metadata,
    69 to FileOperation.Compare, 73 to FileOperation.Encrypt, 74 to FileOperation.Decrypt, 80 to FileOperation.Integrity
)

internal val fileOperationTools = listOf(
    Triple(56, "ZIP Creator", "ज़िप बनाएँ"),
    Triple(58, "File Compressor", "फ़ाइल संपीड़क"),
    Triple(59, "Duplicate File Finder", "समान फ़ाइलें ढूँढें"),
    Triple(62, "File Extension Inspector", "फ़ाइल एक्सटेंशन जाँचें"),
    Triple(63, "File Size Analyzer", "फ़ाइल आकार विश्लेषक"),
    Triple(66, "File Splitter", "फ़ाइल बाँटें"),
    Triple(67, "File Joiner", "फ़ाइल के भाग जोड़ें"),
    Triple(68, "File Metadata Viewer", "फ़ाइल जानकारी"),
    Triple(69, "File Comparison", "फ़ाइल तुलना"),
    Triple(73, "File Encryption", "फ़ाइल एन्क्रिप्शन"),
    Triple(74, "File Decryption", "फ़ाइल डिक्रिप्शन"),
    Triple(80, "File Integrity Checker", "फ़ाइल अखंडता जाँच")
).map { (id, en, hi) ->
    Tool(id, en, hi, if (id in 71..85) Category.Security else Category.Files, emptyList(), FileSpec.Operations, null)
}

internal data class OperationResult(val summary: String, val archive: File? = null)

internal fun runFileOperation(
    operation: FileOperation,
    inputs: List<FileInput>,
    target: File? = null,
    expected: String = "",
    checkCancelled: () -> Unit = {},
    onProgress: (Int) -> Unit = {}
): OperationResult {
    require(inputs.size in operation.min..operation.max) {
        "Select ${operation.min}${if (operation.min == operation.max) "" else "–${operation.max}"} files."
    }
    val limit = 512L * 1024 * 1024
    require(inputs.all { (it.length ?: 0) >= 0 })
    var consumed = 0L
    fun scan(input: FileInput, consume: (ByteArray, Int) -> Unit): Long {
        val buffer = ByteArray(64 * 1024)
        var count = 0L
        input.open().use { source ->
            while (true) {
                checkCancelled()
                val size = source.read(buffer)
                if (size < 0) break
                consumed += size
                require(consumed <= limit) { "Selected files exceed the 512 MiB processing limit." }
                count += size
                consume(buffer, size)
            }
        }
        return count
    }
    fun signature(input: FileInput): Pair<Long, String> {
        val digest = MessageDigest.getInstance("SHA-256")
        val length = scan(input) { buffer, size -> digest.update(buffer, 0, size) }
        return length to digest.digest().joinToString("") { "%02x".format(it) }
    }
    fun extension(name: String): String? = name.lastIndexOf('.').let { index ->
        if (index > 0 && index < name.lastIndex) name.substring(index + 1) else null
    }

    return when (operation) {
        FileOperation.SplitParts -> splitFileParts(inputs.single(),requireNotNull(target),expected.trim().toInt(),checkCancelled)
        FileOperation.JoinParts -> joinFileParts(inputs.single(),requireNotNull(target),checkCancelled)
        FileOperation.Encrypt, FileOperation.Decrypt -> transformEncryptedFile(inputs.single(),requireNotNull(target),expected,operation==FileOperation.Decrypt,checkCancelled)
        FileOperation.VideoTrim, FileOperation.AudioFromVideo, FileOperation.AudioTrim, FileOperation.MuteVideo -> error("Use the media workspace engine.")
        FileOperation.PdfMerge, FileOperation.PdfSplit, FileOperation.PdfRotate, FileOperation.PdfExtract,
        FileOperation.PdfReorder, FileOperation.PdfProtect, FileOperation.PdfUnlock, FileOperation.PdfMetadata,
        FileOperation.PdfDelete, FileOperation.PdfText, FileOperation.PdfTxt -> error("Use the PDF workspace engine.")
        FileOperation.Zip, FileOperation.Gzip -> {
            val output = requireNotNull(target)
            try {
                if (operation == FileOperation.Zip) {
                    ZipOutputStream(output.outputStream().buffered()).use { zip ->
                        inputs.forEachIndexed { index, input ->
                            val safe = input.name.substringAfterLast('/').substringAfterLast('\\')
                                .filter { it.isLetterOrDigit() || it in " ._-" }.trim('.', ' ').take(120)
                            val name = "${index + 1}-${safe.ifBlank { "file" }}"
                            zip.putNextEntry(ZipEntry(name))
                            scan(input) { buffer, size -> zip.write(buffer, 0, size) }
                            zip.closeEntry()
                            onProgress(index + 1)
                        }
                    }
                } else {
                    GZIPOutputStream(output.outputStream().buffered()).use { gzip ->
                        scan(inputs.single()) { buffer, size -> gzip.write(buffer, 0, size) }
                    }
                    onProgress(1)
                }
                checkCancelled()
                OperationResult("${inputs.size} file(s) · $consumed input bytes · ${output.length()} output bytes", output)
            } catch (failure: Exception) {
                output.delete()
                throw failure
            }
        }
        FileOperation.Extension -> {
            val name = inputs.single().name
            OperationResult("$name\nExtension: ${extension(name) ?: "none"}")
        }
        FileOperation.Metadata -> {
            val input = inputs.single()
            OperationResult("${input.name}\nMedia type: ${input.mime ?: "Unknown"}\nSize: ${input.length?.let { "$it bytes" } ?: "Unknown"}")
        }
        FileOperation.Size -> {
            val sizes = inputs.mapIndexed { index, input ->
                val measured = input.length ?: scan(input) { _, _ -> }
                onProgress(index + 1)
                measured
            }
            val total = sizes.fold(0L, Math::addExact)
            OperationResult(inputs.zip(sizes).joinToString("\n") { (input, size) -> "${input.name}: $size bytes" } + "\n\nTotal: $total bytes")
        }
        FileOperation.Compare -> {
            val a = signature(inputs[0])
            onProgress(1)
            val b = signature(inputs[1])
            onProgress(2)
            OperationResult("${if (a == b) "Contents match" else "Contents differ"}\n\n${inputs[0].name}\n${a.second}\n\n${inputs[1].name}\n${b.second}")
        }
        FileOperation.Duplicates -> {
            val groups = inputs.mapIndexed { index, input -> signature(input).also { onProgress(index + 1) } to "${index + 1}. ${input.name}" }
                .groupBy({ it.first }, { it.second }).values.filter { it.size > 1 }
            OperationResult(if (groups.isEmpty()) "No matching files." else groups.joinToString("\n\n") { it.joinToString("\n") })
        }
        FileOperation.Integrity -> {
            val checksum = expected.trim()
            require(checksum.matches(Regex("[a-fA-F0-9]{64}"))) { "Enter an expected SHA-256 value with 64 hexadecimal characters." }
            val actual = signature(inputs.single()).second
            onProgress(1)
            OperationResult("${if (actual.equals(checksum, ignoreCase = true)) "SHA-256 matches" else "SHA-256 differs"}\n\n$actual")
        }
    }
}
