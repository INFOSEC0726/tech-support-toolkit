package com.techsupport.toolkit
import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
class FileCryptoTest {
    @get:Rule val temp=TemporaryFolder()
    private fun data(file:File)=FileInput(file.name,null,file.length(),file::inputStream)
    @Test fun roundTripAndAuthenticationFailures() {
        val source=temp.newFile().apply { writeBytes(ByteArray(70_001) { (it % 251).toByte() }) }
        val encrypted=temp.newFile()
        val clear=temp.newFile()
        transformEncryptedFile(data(source),encrypted,"a long file password",false,{})
        transformEncryptedFile(data(encrypted),clear,"a long file password",true,{})
        assertArrayEquals(source.readBytes(),clear.readBytes())
        assertThrows(IllegalArgumentException::class.java) { transformEncryptedFile(data(encrypted),clear,"an incorrect password",true,{}) }
        assertFalse(clear.exists())
        val bytes=encrypted.readBytes()
        bytes[bytes.lastIndex]=(bytes.last().toInt() xor 1).toByte()
        encrypted.writeBytes(bytes)
        assertThrows(IllegalArgumentException::class.java) { transformEncryptedFile(data(encrypted),clear,"a long file password",true,{}) }
        assertFalse(clear.exists())
    }
}
