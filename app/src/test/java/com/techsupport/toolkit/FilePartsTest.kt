package com.techsupport.toolkit
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
class FilePartsTest {
    @get:Rule val temp = TemporaryFolder()
    private fun data(file:File)=FileInput(file.name,null,file.length(),file::inputStream)
    @Test fun streamsAndJoinsRealParts() {
        val source=temp.newFile().apply { writeBytes(ByteArray(1_050_000) { (it%251).toByte() }) }
        val archive=temp.newFile()
        val joined=temp.newFile()
        assertTrue(splitFileParts(data(source),archive,1,{}).summary.startsWith("2 parts"))
        assertTrue(joinFileParts(data(archive),joined,{}).summary.endsWith("SHA-256 verified"))
        assertArrayEquals(source.readBytes(),joined.readBytes())
        assertThrows(IllegalArgumentException::class.java) { splitFileParts(data(source),archive,0,{}) }
    }
    @Test fun invalidArchiveDoesNotLeavePartialOutput() {
        val archive=temp.newFile()
        ZipOutputStream(archive.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("part-00001.bin"))
            zip.write(byteArrayOf(1,2,3))
            zip.closeEntry()
        }
        val output=temp.newFile()
        assertThrows(IllegalArgumentException::class.java) { joinFileParts(data(archive),output,{}) }
        assertFalse(output.exists())
    }
}
