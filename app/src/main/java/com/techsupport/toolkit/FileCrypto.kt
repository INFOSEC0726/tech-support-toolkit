package com.techsupport.toolkit

import java.io.File
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec

private val signature = byteArrayOf(0x54,0x53,0x4b,0x46,1)
private const val saltSize = 16
private const val nonceSize = 12
private val entropy = SecureRandom()

internal fun transformEncryptedFile(input:FileInput,destination:File,password:String,decrypt:Boolean,checkpoint:()->Unit):OperationResult {
    val limit=32L*1024*1024
    try {
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        var bytes=0L
        input.open().buffered().use { source ->
            val (salt,nonce)=if(decrypt) {
                require(readHeader(source,signature.size).contentEquals(signature)) { "Unrecognised encrypted file format." }
                readHeader(source,saltSize) to readHeader(source,nonceSize)
            } else ByteArray(saltSize).also(entropy::nextBytes) to ByteArray(nonceSize).also(entropy::nextBytes)
            require(salt.size==saltSize && nonce.size==nonceSize) { "Encrypted header is incomplete." }
            cipher.init(if(decrypt) Cipher.DECRYPT_MODE else Cipher.ENCRYPT_MODE,deriveToolkitKey(password,salt),GCMParameterSpec(128,nonce))
            cipher.updateAAD(signature)
            cipher.updateAAD(salt)
            cipher.updateAAD(nonce)
            destination.outputStream().buffered().use { out ->
                if(!decrypt) { out.write(signature);out.write(salt);out.write(nonce) }
                val buffer=ByteArray(64*1024)
                while(true) {
                    checkpoint()
                    val read=source.read(buffer)
                    if(read<0) break
                    bytes+=read
                    require(bytes<=limit+(if(decrypt) 16 else 0)) { "File encryption supports up to 32 MiB." }
                    cipher.update(buffer,0,read)?.let(out::write)
                }
                val final=try { cipher.doFinal() } catch (failure:AEADBadTagException) {
                    throw IllegalArgumentException("Incorrect password or damaged encrypted data.",failure)
                }
                out.write(final)
                final.fill(0)
                buffer.fill(0)
            }
        }
        checkpoint()
        return OperationResult("${if(decrypt) "Authenticated file decrypted" else "File encrypted with AES-256-GCM"} · ${destination.length()} bytes",destination)
    } catch (failure:Exception) {
        destination.delete()
        throw failure
    }
}

private fun readHeader(source:java.io.InputStream,size:Int):ByteArray =
    ByteArray(size).also { java.io.DataInputStream(source).readFully(it) }