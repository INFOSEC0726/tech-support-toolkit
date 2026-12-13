package com.techsupport.toolkit

import java.io.File
import java.util.zip.GZIPInputStream
import java.util.zip.ZipFile
import org.junit.Assert.*
import org.junit.Test

class FileOperationsTest {
    private fun input(name: String, content: String, known: Boolean = true) =
        FileInput(name, "text/plain", if (known) content.toByteArray().size.toLong() else null) {
            content.byteInputStream()
        }

    @Test fun zipRoundTrip() {
        val output = File.createTempFile("fixture", ".zip")
        try {
            runFileOperation(FileOperation.Zip, listOf(input("../a.txt", "one"), input("a.txt", "two")), output)
            ZipFile(output).use { zip ->
                assertEquals(listOf("1-a.txt", "2-a.txt"), zip.entries().toList().map { it.name })
                assertEquals("two", zip.getInputStream(zip.getEntry("2-a.txt")).reader().readText())
            }
            assertThrows(IllegalArgumentException::class.java) { runFileOperation(FileOperation.Zip, emptyList(), output) }
        } finally { output.delete() }
    }
    @Test fun gzipRoundTripAndCancellation() {
        val output = File.createTempFile("fixture", ".gz")
        try {
            runFileOperation(FileOperation.Gzip, listOf(input("a", "sample")), output)
            assertEquals("sample", GZIPInputStream(output.inputStream()).reader().use { it.readText() })
            assertThrows(java.util.concurrent.CancellationException::class.java) {
                runFileOperation(FileOperation.Gzip, listOf(input("a", "sample")), output, checkCancelled = { throw java.util.concurrent.CancellationException() })
            }
            assertFalse(output.exists())
        } finally { output.delete() }
    }
    @Test fun duplicatesUseContent() {
        val result = runFileOperation(FileOperation.Duplicates, listOf(input("a", "one"), input("b", "one"), input("a", "two")))
        assertEquals("1. a\n2. b", result.summary)
    }
    @Test fun extensionInspection() {
        assertTrue(runFileOperation(FileOperation.Extension, listOf(input("backup.tar.gz", ""))).summary.endsWith("gz"))
        assertTrue(runFileOperation(FileOperation.Extension, listOf(input(".hidden", ""))).summary.endsWith("none"))
    }
    @Test fun sizeAnalysisMeasuresUnknownLength() {
        assertTrue(runFileOperation(FileOperation.Size, listOf(input("a", "abc", false), input("b", "de"))).summary.endsWith("Total: 5 bytes"))
    }
    @Test fun metadataShowsProviderValues() {
        assertEquals("readme.txt\nMedia type: text/plain\nSize: 3 bytes", runFileOperation(FileOperation.Metadata, listOf(input("readme.txt", "abc"))).summary)
    }
    @Test fun comparesEqualSizeDifferentContents() {
        val a = input("a", "abc")
        assertTrue(runFileOperation(FileOperation.Compare, listOf(a, input("b", "abd"))).summary.startsWith("Contents differ"))
        assertTrue(runFileOperation(FileOperation.Compare, listOf(a, input("b", "abc"))).summary.startsWith("Contents match"))
    }
    @Test fun verifiesKnownHash() {
        val a = input("a", "abc")
        val hash = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
        assertTrue(runFileOperation(FileOperation.Integrity, listOf(a), expected = hash).summary.startsWith("SHA-256 matches"))
        assertThrows(IllegalArgumentException::class.java) { runFileOperation(FileOperation.Integrity, listOf(a), expected = "abc") }
    }
}
