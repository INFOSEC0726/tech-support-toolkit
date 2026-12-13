package com.techsupport.toolkit

import java.io.File
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

private const val partLimit = 512L * 1024 * 1024
private const val manifest = "toolkit-parts.txt"
private fun partName(number: Int) = String.format(Locale.ROOT,"part-%05d.bin",number)
private fun ByteArray.hexDigest() = joinToString("") { "%02x".format(it) }

internal fun splitFileParts(input: FileInput, output: File, sizeMiB: Int, checkpoint: () -> Unit): OperationResult {
    require(sizeMiB in 1..64) { "Enter a part size between 1 and 64 MiB." }
    val chunk = sizeMiB * 1024L * 1024
    val sha = MessageDigest.getInstance("SHA-256")
    var total = 0L
    var parts = 0
    val buffer = ByteArray(64 * 1024)
    try {
        ZipOutputStream(output.outputStream().buffered()).use { zip ->
            input.open().buffered().use { source ->
                var inPart = 0L
                while (true) {
                    checkpoint()
                    val read = source.read(buffer, 0, minOf(buffer.size.toLong(),chunk-inPart).toInt())
                    if (read < 0) break
                    if (read == 0) continue
                    if (inPart == 0L) zip.putNextEntry(ZipEntry(partName(++parts)))
                    total += read
                    require(total <= partLimit) { "The input exceeds the 512 MiB limit." }
                    sha.update(buffer, 0, read)
                    zip.write(buffer, 0, read)
                    inPart += read
                    if (inPart == chunk) {
                        zip.closeEntry()
                        inPart = 0L
                    }
                }
                if (inPart > 0) zip.closeEntry()
            }
            require(parts > 0) { "The source file is empty." }
            zip.putNextEntry(ZipEntry(manifest))
            zip.write("TSK-PARTS-1\n$parts\n$total\n${sha.digest().hexDigest()}\n".toByteArray())
            zip.closeEntry()
        }
        checkpoint()
        return OperationResult("$parts parts · $total source bytes · ${output.length()} ZIP bytes",output)
    } catch (failure: Exception) {
        output.delete()
        throw failure
    }
}

internal fun joinFileParts(input: FileInput, output: File, checkpoint: () -> Unit): OperationResult {
    val sha = MessageDigest.getInstance("SHA-256")
    var total = 0L
    var count = 0
    val buffer = ByteArray(64 * 1024)
    try {
        output.outputStream().buffered().use { out ->
            ZipInputStream(input.open().buffered()).use { zip ->
                while (true) {
                    checkpoint()
                    val entry = requireNotNull(zip.nextEntry) { "The Toolkit parts manifest is missing." }
                    if (entry.name == manifest) {
                        val header = java.io.ByteArrayOutputStream()
                        while (true) {
                            val bytes = zip.read(buffer,0,128)
                            if (bytes < 0) break
                            require(header.size()+bytes <= 128) { "Invalid Toolkit parts manifest." }
                            header.write(buffer,0,bytes)
                        }
                        val expected = "TSK-PARTS-1\n$count\n$total\n${sha.digest().hexDigest()}\n"
                        require(count > 0 && header.toByteArray().contentEquals(expected.toByteArray()) && zip.nextEntry == null) {
                            "The parts do not match the original checksum or order."
                        }
                        break
                    }
                    require(!entry.isDirectory && ++count<=512 && entry.name==partName(count)) { "Parts are missing or out of sequence." }
                    while (true) {
                        checkpoint()
                        val bytes = zip.read(buffer)
                        if (bytes < 0) break
                        total += bytes
                        require(total <= partLimit) { "The joined file exceeds the 512 MiB limit." }
                        sha.update(buffer,0,bytes)
                        out.write(buffer,0,bytes)
                    }
                    zip.closeEntry()
                }
            }
        }
        checkpoint()
        return OperationResult("$count parts joined · $total bytes · SHA-256 verified",output)
    } catch (failure: Exception) {
        output.delete()
        throw failure
    }
}
