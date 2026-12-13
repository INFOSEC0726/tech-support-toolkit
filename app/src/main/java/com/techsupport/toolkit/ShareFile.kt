package com.techsupport.toolkit

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File
import java.util.UUID

internal fun writeShare(context: Context, extension: String, write: (File)->Unit): android.net.Uri {
    val dir=File(context.cacheDir,"sent").apply { mkdirs() }
    val cutoff=System.currentTimeMillis()-86_400_000L
    dir.listFiles()?.filter { it.lastModified()<cutoff }?.forEach { it.delete() }
    val path=File(dir,"toolkit-${UUID.randomUUID()}.$extension")
    try { write(path) } catch(e:Exception) { path.delete(); throw e }
    return FileProvider.getUriForFile(context,"${context.packageName}.exports",path)
}
internal fun shareUri(context: Context, uri: android.net.Uri, type: String) {
    val send=Intent(Intent.ACTION_SEND).setType(type).putExtra(Intent.EXTRA_STREAM,uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData=ClipData.newUri(context.contentResolver,"Toolkit output",uri)
    context.startActivity(Intent.createChooser(send,null))
}
