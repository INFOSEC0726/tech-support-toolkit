package com.techsupport.toolkit

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal enum class FileSpec(val mime: String, val outputMime: String?, val extension: String?) {
    Speech("*/*",null,null),
    UtilityDesk("*/*",null,null),
    Scanner("image/*",null,null),
    Operations("*/*",null,null),
    ImageStudio("image/*",null,null),
    PdfCount("application/pdf",null,null),
    PdfView("application/pdf",null,null),
    ImageCompress("image/*","image/jpeg","jpg"),
    VideoFrame("video/*","image/png","png")
}

internal val fileTools=listOf(
    Tool(16,"PDF Page Counter","पीडीएफ पृष्ठ गणक",Category.PDF,emptyList(),FileSpec.PdfCount,null),
    Tool(20,"PDF Viewer","पीडीएफ व्यूअर",Category.PDF,emptyList(),FileSpec.PdfView,null),
    Tool(21,"Image Compressor","छवि संपीड़क",Category.Image,emptyList(),FileSpec.ImageCompress,null),
    Tool(52,"Video Frame Extractor","वीडियो फ़्रेम निकालें",Category.Media,emptyList(),FileSpec.VideoFrame,null)
)

internal data class PickedFile(val uri: Uri,val name: String,val size: Long?)
internal data class FileResult(val caption: String,val preview: Bitmap?=null,val output: ByteArray?=null,val original: Bitmap?=null)

internal fun fileInfo(context: Context, uri: Uri): PickedFile {
    val resolver=context.contentResolver
    return resolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE),null,null,null)?.use { cursor ->
        if(cursor.moveToFirst()) PickedFile(uri,cursor.getString(0) ?: "Document",if(cursor.isNull(1)) null else cursor.getLong(1))
        else null
    } ?: PickedFile(uri,"Document",null)
}

internal fun renderFile(context: Context, file: PickedFile, spec: FileSpec, option: Int): FileResult {
    val resolver=context.contentResolver
    return when(spec) {
        FileSpec.Speech, FileSpec.UtilityDesk, FileSpec.Scanner, FileSpec.Operations, FileSpec.ImageStudio -> error("Use the multi-document workspace.")
        FileSpec.PdfCount, FileSpec.PdfView -> {
            val descriptor=checkNotNull(resolver.openFileDescriptor(file.uri,"r"))
            val renderer=try { PdfRenderer(descriptor) } catch(e:Exception) { descriptor.close(); throw e }
            renderer.use { pdf ->
                if(spec==FileSpec.PdfCount) FileResult("${pdf.pageCount} pages")
                else {
                    require(option in 1..pdf.pageCount) { "Page is outside this document." }
                    pdf.openPage(option-1).use { page ->
                        val scale=1400f/maxOf(page.width,page.height)
                        val preview=Bitmap.createBitmap((page.width*scale).toInt().coerceAtLeast(1),(page.height*scale).toInt().coerceAtLeast(1),Bitmap.Config.ARGB_8888)
                        preview.eraseColor(android.graphics.Color.WHITE)
                        page.render(preview,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        FileResult("Page $option of ${pdf.pageCount}",preview)
                    }
                }
            }
        }
        FileSpec.ImageCompress -> {
            require(option in 1..100)
            fun stream()=checkNotNull(resolver.openInputStream(file.uri))
            val bounds=BitmapFactory.Options().apply { inJustDecodeBounds=true }
            stream().use { BitmapFactory.decodeStream(it,null,bounds) }
            require(bounds.outWidth>0 && bounds.outHeight>0)
            var sample=1
            while(bounds.outWidth/sample>3000 || bounds.outHeight/sample>3000) sample*=2
            val decoded=stream().use { checkNotNull(BitmapFactory.decodeStream(it,null,BitmapFactory.Options().apply { inSampleSize=sample })) }
            val orientation=try {
                stream().use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION,ExifInterface.ORIENTATION_NORMAL) }
            } catch (_:java.io.IOException) { ExifInterface.ORIENTATION_NORMAL }
            val matrix=Matrix().apply {
                when(orientation) {
                    ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> setScale(-1f,1f)
                    ExifInterface.ORIENTATION_ROTATE_180 -> setRotate(180f)
                    ExifInterface.ORIENTATION_FLIP_VERTICAL -> setScale(1f,-1f)
                    ExifInterface.ORIENTATION_TRANSPOSE -> { setRotate(90f);postScale(-1f,1f) }
                    ExifInterface.ORIENTATION_ROTATE_90 -> setRotate(90f)
                    ExifInterface.ORIENTATION_TRANSVERSE -> { setRotate(-90f);postScale(-1f,1f) }
                    ExifInterface.ORIENTATION_ROTATE_270 -> setRotate(-90f)
                }
            }
            val original=Bitmap.createBitmap(decoded,0,0,decoded.width,decoded.height,matrix,true)
            if(original!==decoded) decoded.recycle()
            val flattened=Bitmap.createBitmap(original.width,original.height,Bitmap.Config.ARGB_8888)
            android.graphics.Canvas(flattened).apply {
                drawColor(android.graphics.Color.WHITE)
                drawBitmap(original,0f,0f,null)
            }
            val bytes=ByteArrayOutputStream().use { out ->
                check(flattened.compress(Bitmap.CompressFormat.JPEG,option,out));out.toByteArray()
            }
            flattened.recycle()
            val preview=checkNotNull(BitmapFactory.decodeByteArray(bytes,0,bytes.size))
            val sizeNote=if(file.size!=null && bytes.size>=file.size) " The output is not smaller at this quality." else ""
            FileResult("${preview.width} × ${preview.height} · ${bytes.size} bytes.$sizeNote",preview,bytes,original)
        }
        FileSpec.VideoFrame -> {
            require(option>=0)
            val media=MediaMetadataRetriever()
            try {
                media.setDataSource(context,file.uri)
                val duration=media.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                    ?: error("The file does not provide a duration.")
                require(option.toLong()<duration) { "That timestamp is past the end of the video." }
                val w=media.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: error("Video width is unavailable.")
                val h=media.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: error("Video height is unavailable.")
                require(w>0 && h>0)
                val scale=minOf(1f,1600f/maxOf(w,h))
                val bitmap=if(android.os.Build.VERSION.SDK_INT>=27) {
                    media.getScaledFrameAtTime(option*1000L,MediaMetadataRetriever.OPTION_CLOSEST,(w*scale).toInt().coerceAtLeast(1),(h*scale).toInt().coerceAtLeast(1))
                } else {
                    require(w.toLong()*h<=4_000_000)
                    media.getFrameAtTime(option*1000L,MediaMetadataRetriever.OPTION_CLOSEST)
                } ?: error("This video could not be decoded.")
                val bytes=ByteArrayOutputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it));it.toByteArray() }
                FileResult("Frame near $option ms · ${bitmap.width} × ${bitmap.height} · $duration ms video",bitmap,bytes)
            } finally { media.release() }
        }
    }
}

@Composable internal fun FileWorkspace(
    page: Modifier, tool: Tool, hindi: Boolean, saved: Boolean, back: ()->Unit, toggle: ()->Unit, record: ()->Unit
) {
    val context=androidx.compose.ui.platform.LocalContext.current
    val scope=rememberCoroutineScope()
    val spec=checkNotNull(tool.file)
    fun tr(en:String,hi:String)=if(hindi) hi else en
    val initial=when(spec) { FileSpec.ImageCompress -> "75"; FileSpec.PdfView -> "1"; else -> "0" }
    var option by remember { mutableStateOf(initial) }
    var selected by remember { mutableStateOf<PickedFile?>(null) }
    var result by remember { mutableStateOf<FileResult?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }
    var original by remember { mutableStateOf(false) }
    val pick=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if(uri!=null) scope.launch {
            try {
                selected=withContext(Dispatchers.IO) { fileInfo(context,uri) }
                result=null;problem=null;original=false;option=initial
            } catch(e: CancellationException) { throw e }
            catch(_:Exception) { problem=tr("The document could not be opened.","दस्तावेज़ खोला नहीं जा सका।") }
        }
    }
    val save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(spec.outputMime ?: "application/octet-stream")) { uri ->
        val bytes=result?.output
        if(uri!=null && bytes!=null) scope.launch {
            try { withContext(Dispatchers.IO) { checkNotNull(context.contentResolver.openOutputStream(uri,"wt")).use { it.write(bytes) } } }
            catch(e: CancellationException) { throw e }
            catch(_:Exception) { problem=tr("The destination could not be written.","चुने गए स्थान पर सहेजा नहीं जा सका।") }
        }
    }

    Column(page.verticalScroll(rememberScrollState()).padding(bottom=20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
            TextButton(onClick=back) { Text(tr("‹ Back","‹ वापस")) }
            TextButton(onClick=toggle) { Text(if(saved) tr("★ Favourite","★ पसंदीदा") else tr("☆ Favourite","☆ पसंदीदा")) }
        }
        Mark(tool.category.name,Modifier.size(30.dp),MaterialTheme.colorScheme.primary)
        Text(tr(tool.en,tool.hi),style=MaterialTheme.typography.headlineMedium)
        ElevatedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(7.dp)) {
                Text(selected?.name ?: tr("Choose a local file","स्थानीय फ़ाइल चुनें"),style=MaterialTheme.typography.titleMedium)
                selected?.size?.let { Text(tr("$it bytes","$it बाइट")) }
                FilledTonalButton(enabled=job==null,onClick={pick.launch(arrayOf(spec.mime))}) { Text(tr("Browse files","फ़ाइलें देखें")) }
            }
        }
        when(spec) {
            FileSpec.ImageCompress -> {
                Text(tr("JPEG quality $option%","JPEG गुणवत्ता $option%"))
                Slider(value=option.toFloat(),onValueChange={option=it.toInt().toString()},valueRange=1f..100f,enabled=job==null)
                Text(tr("JPEG uses a white background for transparent areas.","JPEG पारदर्शी भागों के लिए सफ़ेद पृष्ठभूमि रखता है।"))
            }
            FileSpec.PdfView, FileSpec.VideoFrame -> OutlinedTextField(option,{ if(it.length<=9) option=it },Modifier.fillMaxWidth(),enabled=job==null,singleLine=true,
                label={Text(if(spec==FileSpec.PdfView) tr("Page number","पृष्ठ संख्या") else tr("Timestamp in milliseconds","मिलीसेकंड में समय"))})
            else -> Unit
        }
        Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            Button(enabled=selected!=null && job==null,onClick={
                val source=selected ?: return@Button
                job=scope.launch {
                    problem=null;result=null;original=false
                    try {
                        val value=option.toInt()
                        result=withContext(Dispatchers.IO) { renderFile(context,source,spec,value) }
                        record()
                    } catch(e: CancellationException) { throw e }
                    catch(_:Exception) { problem=tr("Check that the file is supported and the requested value is in range.","फ़ाइल का स्वरूप और चुना गया मान जाँचें।") }
                    finally { job=null }
                }
            }) { Text(tr("Process file","फ़ाइल प्रोसेस करें")) }
            if(job!=null) OutlinedButton(onClick={ job?.cancel() }) { Text(tr("Cancel","रद्द करें")) }
        }
        if(job!=null) LinearProgressIndicator(Modifier.fillMaxWidth())
        problem?.let { Text(it,color=MaterialTheme.colorScheme.error) }
        result?.let { output ->
            Text(output.caption,style=MaterialTheme.typography.titleMedium)
            if(output.original!=null) FilterChip(selected=original,onClick={original=!original},label={Text(if(original) tr("Original","मूल") else tr("Output","परिणाम"))})
            val bitmap=if(original) output.original else output.preview
            if(bitmap!=null) Image(bitmap.asImageBitmap(),tr("Document preview","दस्तावेज़ पूर्वावलोकन"),Modifier.fillMaxWidth().heightIn(max=440.dp))
            output.output?.let { bytes ->
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    Button(onClick={save.launch("toolkit-output.${spec.extension}")}) { Text(tr("Save output","नतीजा सहेजें")) }
                    OutlinedButton(onClick={
                        scope.launch {
                            try {
                                val uri=withContext(Dispatchers.IO) { writeShare(context,checkNotNull(spec.extension)) { it.writeBytes(bytes) } }
                                shareUri(context,uri,checkNotNull(spec.outputMime))
                            } catch(e: CancellationException) { throw e }
                            catch(_: Exception) { problem=tr("The output could not be shared.","परिणाम साझा नहीं किया जा सका।") }
                        }
                    }) { Text(tr("Share","साझा करें")) }
                }
            }
        }
    }
}
