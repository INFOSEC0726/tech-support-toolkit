package com.techsupport.toolkit

import com.google.gson.GsonBuilder
import com.google.gson.JsonParser
import com.google.gson.Strictness
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import java.io.StringReader
import java.io.StringWriter
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import javax.xml.parsers.DocumentBuilderFactory
import javax.xml.transform.OutputKeys
import javax.xml.transform.TransformerFactory
import javax.xml.transform.dom.DOMSource
import javax.xml.transform.stream.StreamResult
import org.xml.sax.InputSource

private val content = Field("Text", "पाठ")
private val password = Field("Password (at least 12 characters)", "पासवर्ड (कम से कम 12 वर्ण)")
private val json = Field("JSON document", "JSON दस्तावेज़")

internal val documentTools = listOf(
    Tool(82,"Text Encryption","पाठ एन्क्रिप्शन",Category.Security,listOf(content,password)) { encryptText(it[0],it[1]) },
    Tool(83,"Text Decryption","पाठ डिक्रिप्शन",Category.Security,listOf(Field("Encrypted text","एन्क्रिप्ट किया गया पाठ"),password)) { decryptText(it[0],it[1]) },
    Tool(84,"Sensitive Text Masking","संवेदनशील पाठ छिपाएँ",Category.Security,listOf(content,Field("Number of trailing characters to keep","अंतिम दृश्यमान वर्णों की संख्या"))) {
        val points=it[0].codePoints().toArray()
        val keep=it[1].trim().toInt()
        require(keep in 0..points.size)
        "•".repeat(points.size-keep)+String(points,points.size-keep,keep)
    },
    Tool(95,"Text Comparison","पाठ तुलना",Category.Text,listOf(Field("Original text","मूल पाठ"),Field("Revised text","संशोधित पाठ"))) {
        val (first,second)=it
        val a=first.lines(); val b=second.lines()
        if(first==second) "Identical" else buildString {
            for (i in 0 until maxOf(a.size,b.size)) {
                if(a.getOrNull(i)==b.getOrNull(i)) continue
                appendLine("Line ${i+1}")
                a.getOrNull(i)?.let { appendLine("- $it") }
                b.getOrNull(i)?.let { appendLine("+ $it") }
            }
        }.trimEnd()
    },
    Tool(100,"Text Editor","पाठ संपादक",Category.Text,listOf(content)) { it[0] },
    Tool(116,"JSON Formatter","JSON फ़ॉर्मैटर",Category.Developer,listOf(json)) {
        GsonBuilder().setPrettyPrinting().disableHtmlEscaping().serializeNulls().create().toJson(parseJson(it[0]))
    },
    Tool(117,"JSON Validator","JSON सत्यापक",Category.Developer,listOf(json)) {
        parseJson(it[0]); "Valid JSON"
    },
    Tool(118,"XML Formatter","XML फ़ॉर्मैटर",Category.Developer,listOf(Field("XML document","XML दस्तावेज़"))) { formatXml(it[0]) }
)

private fun parseJson(text: String): com.google.gson.JsonElement {
    require(text.isNotBlank())
    return JsonReader(StringReader(text)).use { reader ->
        reader.strictness = Strictness.STRICT
        JsonParser.parseReader(reader).also { require(reader.peek()==JsonToken.END_DOCUMENT) }
    }
}

private fun formatXml(text: String): String {
    // Android and desktop parser factories differ in supported feature switches.
    // Reject declarations before parsing and block entity resolution at the parser boundary.
    require(!text.contains("<!DOCTYPE",ignoreCase=true) && !text.contains("<!ENTITY",ignoreCase=true))
    val parser=DocumentBuilderFactory.newInstance().apply {
        isNamespaceAware=true
        isExpandEntityReferences=false
    }.newDocumentBuilder()
    parser.setEntityResolver { _, _ -> throw org.xml.sax.SAXException("External entities are disabled.") }
    val document=parser.parse(InputSource(StringReader(text)))
    return StringWriter().also { out ->
        TransformerFactory.newInstance().newTransformer().apply {
            setOutputProperty(OutputKeys.INDENT,"yes")
            setOutputProperty(OutputKeys.ENCODING,"UTF-8")
        }.transform(DOMSource(document),StreamResult(out))
    }.toString()
}

private const val header="TST1:"
private val rng=SecureRandom()
internal fun deriveToolkitKey(password: String, salt: ByteArray): SecretKeySpec {
    require(password.length in 12..1024) { "Enter a password with 12–1024 characters." }
    val chars=password.toCharArray()
    val spec=PBEKeySpec(chars,salt,600_000,256)
    chars.fill('\u0000')
    return try {
        val bytes=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        try { SecretKeySpec(bytes,"AES") } finally { bytes.fill(0) }
    } finally { spec.clearPassword() }
}
private fun encryptText(text: String, password: String): String {
    val salt=ByteArray(16).also(rng::nextBytes)
    val nonce=ByteArray(12).also(rng::nextBytes)
    val cipher=Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE,deriveToolkitKey(password,salt),GCMParameterSpec(128,nonce))
    cipher.updateAAD(header.toByteArray())
    return header+Base64.getEncoder().encodeToString(salt+nonce+cipher.doFinal(text.toByteArray()))
}
private fun decryptText(token: String, password: String): String {
    val value=token.trim()
    require(value.startsWith(header))
    val bytes=Base64.getDecoder().decode(value.removePrefix(header))
    require(bytes.size>=44)
    val cipher=Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.DECRYPT_MODE,deriveToolkitKey(password,bytes.copyOfRange(0,16)),GCMParameterSpec(128,bytes.copyOfRange(16,28)))
    cipher.updateAAD(header.toByteArray())
    return cipher.doFinal(bytes,28,bytes.size-28).decodeToString(throwOnInvalidSequence=true)
}
