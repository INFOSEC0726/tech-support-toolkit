package com.techsupport.toolkit

import java.util.Base64
import org.junit.Assert.*
import org.junit.Test

class DocumentToolsTest {
    private fun run(id:Int,vararg args:String)=tools.single { it.id==id }.process!!.invoke(args.toList())

    @Test fun authenticatedEncryption() {
        val password="synthetic password"
        val token=run(82,"नमस्ते",password)
        assertEquals("नमस्ते",run(83,token,password))
        assertNotEquals(token,run(82,"नमस्ते",password))
        assertThrows(IllegalArgumentException::class.java) { run(82,"input","short") }
        assertThrows(javax.crypto.AEADBadTagException::class.java) { run(83,token,"incorrect password") }
        val bytes=Base64.getDecoder().decode(token.removePrefix("TST1:"))
        bytes[bytes.lastIndex]=(bytes.last().toInt() xor 1).toByte()
        assertThrows(javax.crypto.AEADBadTagException::class.java) { run(83,"TST1:"+Base64.getEncoder().encodeToString(bytes),password) }
    }
    @Test fun masking() {
        assertEquals("••c",run(84,"😀bc","1"))
        assertThrows(IllegalArgumentException::class.java) { run(84,"abc","4") }
    }
    @Test fun comparison() {
        assertEquals("Identical",run(95,"hi","hi"))
        assertEquals("Line 2\n- b\n+ c",run(95,"a\nb","a\nc"))
    }
    @Test fun editorPreservesText() = assertEquals("नमस्ते\n",run(100,"नमस्ते\n"))
    @Test fun jsonIsStrict() {
        assertEquals("{\n  \"a\": null\n}",run(116,"{\"a\":null}"))
        assertEquals("Valid JSON",run(117,"[1,true]"))
        assertThrows(Exception::class.java) { run(116,"{'a':1}") }
        assertThrows(Exception::class.java) { run(117,"{} []") }
    }
    @Test fun xmlRejectsExternalDeclarations() {
        assertTrue(run(118,"<root><n>2</n></root>").contains("<n>2</n>"))
        assertThrows(IllegalArgumentException::class.java) { run(118,"<!DOCTYPE root><root/>") }
    }
}
