package com.techsupport.toolkit

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.view.HapticFeedbackConstants
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.findViewTreeLifecycleOwner
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.Result
import com.google.zxing.common.HybridBinarizer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

internal val scannerTools = listOf(
    Tool(142,"QR Code Scanner","क्यूआर कोड स्कैनर",Category.Utility,emptyList(),FileSpec.Scanner,null),
    Tool(144,"Barcode Scanner","बारकोड स्कैनर",Category.Utility,emptyList(),FileSpec.Scanner,null)
)

internal fun decodeSymbol(qrOnly:Boolean, source:LuminanceSource): Result? {
    val formats = if (qrOnly) listOf(BarcodeFormat.QR_CODE) else listOf(
        BarcodeFormat.QR_CODE,BarcodeFormat.EAN_13,BarcodeFormat.EAN_8,
        BarcodeFormat.UPC_A,BarcodeFormat.CODE_128,BarcodeFormat.CODE_39,BarcodeFormat.DATA_MATRIX
    )
    val reader = MultiFormatReader()
    return try {
        val result=reader.decode(BinaryBitmap(HybridBinarizer(source)),
            mapOf(DecodeHintType.POSSIBLE_FORMATS to formats,DecodeHintType.TRY_HARDER to true))
        result.takeIf { it.text.isNotEmpty() && it.text.length<=16384 }
    } catch (_: ReaderException) { null }
    finally { reader.reset() }
}

internal fun decodeSelectedCodeImage(qrOnly: Boolean, open: () -> java.io.InputStream): Result? {
    val bitmap = readStudioImage(open)
    return try {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        decodeSymbol(qrOnly, RGBLuminanceSource(bitmap.width, bitmap.height, pixels))
    } finally {
        bitmap.recycle()
    }
}

@Composable internal fun CodeScanner(
    page:Modifier,tool:Tool,hindi:Boolean,saved:Boolean,back:()->Unit,toggle:()->Unit,record:()->Unit
) {
    val context=LocalContext.current
    val view=LocalView.current
    val scope=rememberCoroutineScope()
    val qr=tool.id==142
    fun tr(en:String,hi:String)=if(hindi) hi else en
    var live by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var torch by remember { mutableStateOf(false) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var output by remember { mutableStateOf<Result?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    fun found(value:Result) {
        output=value
        live=false
        torch=false
        message=null
        val feedback = if (android.os.Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM
        else HapticFeedbackConstants.VIRTUAL_KEY
        view.performHapticFeedback(feedback)
        record()
    }
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if(granted) { output=null;message=null;live=true }
        else message=tr("Camera access was declined. You can still choose an image.","कैमरे की अनुमति नहीं मिली। आप छवि चुन सकते हैं।")
    }
    val image=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if(uri!=null) scope.launch {
            live=false
            torch=false
            busy=true
            output=null
            message=null
            try {
                val decoded=withContext(Dispatchers.IO) {
                    decodeSelectedCodeImage(qr) { checkNotNull(context.contentResolver.openInputStream(uri)) }
                }
                if(decoded!=null) found(decoded)
                else message=tr("No supported code was found in the image.","छवि में कोई समर्थित कोड नहीं मिला।")
            } catch(e:CancellationException) { throw e }
            catch(_:Exception) { message=tr("The image could not be opened.","छवि नहीं खोली जा सकी।") }
            finally { busy=false }
        }
    }
    Column(page.verticalScroll(rememberScrollState()).padding(bottom=24.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
            TextButton(onClick=back) { Text(tr("‹ Back","‹ वापस")) }
            TextButton(onClick=toggle) { Text(if(saved) tr("★ Favourite","★ पसंदीदा") else tr("☆ Favourite","☆ पसंदीदा")) }
        }
        Mark("Utility",Modifier.size(30.dp),MaterialTheme.colorScheme.primary)
        Text(tr(tool.en,tool.hi),style=MaterialTheme.typography.headlineMedium)
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            Button(enabled=!busy,onClick={
                if(live) { live=false;torch=false }
                else if(ContextCompat.checkSelfPermission(context,Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED) {
                    output=null;message=null;live=true
                } else permission.launch(Manifest.permission.CAMERA)
            }) { Text(if(live) tr("Stop camera","कैमरा रोकें") else tr("Start camera","कैमरा चालू करें")) }
            OutlinedButton(enabled=!busy,onClick={ live=false;torch=false;image.launch(arrayOf("image/*")) }) {
                Text(tr("Choose image","छवि चुनें"))
            }
        }
        if(live) {
            Text(tr("Position a code inside the camera view.","कोड को कैमरे के दृश्य में रखें।"))
            CameraScanPreview(qr,{camera=it},{camera=null;live=false;message=tr("Camera unavailable. Try an image.","कैमरा उपलब्ध नहीं है। छवि का उपयोग करें।")},::found)
            if(camera?.cameraInfo?.hasFlashUnit()==true) FilterChip(torch,{
                val next=!torch
                val request=camera?.cameraControl?.enableTorch(next)
                request?.addListener({ torch=runCatching { request.get();next }.getOrElse { torch } },ContextCompat.getMainExecutor(context))
            },label={Text(if(torch) tr("Torch on","टॉर्च चालू") else tr("Torch off","टॉर्च बंद"))})
        }
        if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        message?.let { Text(it,color=MaterialTheme.colorScheme.error) }
        output?.let { code ->
            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Text(code.barcodeFormat.name,style=MaterialTheme.typography.titleMedium)
                    SelectionContainer { Text(code.text) }
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick={
                            context.getSystemService(ClipboardManager::class.java)
                                ?.setPrimaryClip(ClipData.newPlainText("Scanned code",code.text))
                            message=tr("Copied to clipboard.","क्लिपबोर्ड पर कॉपी किया गया।")
                        }) { Text(tr("Copy","कॉपी करें")) }
                        TextButton(onClick={
                            val send=Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,code.text)
                            runCatching { context.startActivity(Intent.createChooser(send,null)) }
                                .onFailure { message=tr("Sharing is unavailable.","साझा करना उपलब्ध नहीं है।") }
                        }) { Text(tr("Share","साझा करें")) }
                    }
                }
            }
        }
    }
}

@Composable private fun CameraScanPreview(qr:Boolean,onCamera:(Camera?)->Unit,onError:()->Unit,onResult:(Result)->Unit) {
    val context=LocalContext.current
    val owner=LocalView.current.findViewTreeLifecycleOwner()
    val previewView=remember(context) { PreviewView(context).apply { implementationMode=PreviewView.ImplementationMode.COMPATIBLE } }
    val currentCamera by rememberUpdatedState(onCamera)
    val currentError by rememberUpdatedState(onError)
    val currentResult by rememberUpdatedState(onResult)
    AndroidView({previewView},Modifier.fillMaxWidth().height(300.dp))
    DisposableEffect(owner,qr) {
        val main=ContextCompat.getMainExecutor(context)
        val background=Executors.newSingleThreadExecutor()
        val disposed=AtomicBoolean(false)
        val delivered=AtomicBoolean(false)
        val preview=Preview.Builder().build().apply { setSurfaceProvider(previewView.surfaceProvider) }
        val analyzer=ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
        val future=ProcessCameraProvider.getInstance(context)
        var provider:ProcessCameraProvider?=null
        var previous=0L
        analyzer.setAnalyzer(background) { frame ->
            try {
                val now=android.os.SystemClock.elapsedRealtime()
                if(!delivered.get() && now-previous>=150L) {
                    previous=now
                    val w=frame.width
                    val h=frame.height
                    val plane=frame.planes[0]
                    val buffer=plane.buffer
                    val start=buffer.position()
                    val data=ByteArray(w*h)
                    for(y in 0 until h) for(x in 0 until w) data[y*w+x]=buffer.get(start+y*plane.rowStride+x*plane.pixelStride)
                    val direct=decodeSymbol(qr,PlanarYUVLuminanceSource(data,w,h,0,0,w,h,false))
                    val result=direct ?: if(!qr) {
                        val rotated=ByteArray(data.size)
                        for(y in 0 until h) for(x in 0 until w) rotated[x*h+h-1-y]=data[y*w+x]
                        decodeSymbol(false,PlanarYUVLuminanceSource(rotated,h,w,0,0,h,w,false))
                    } else null
                    if(result!=null && delivered.compareAndSet(false,true)) main.execute { if(!disposed.get()) currentResult(result) }
                }
            } catch (_: IndexOutOfBoundsException) {
                // Some camera buffers are invalid when a hardware stream is interrupted.
            } finally { frame.close() }
        }
        future.addListener({
            if(!disposed.get()) {
                try {
                    val session=future.get()
                    provider=session
                    val selector=if(session.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) CameraSelector.DEFAULT_BACK_CAMERA else CameraSelector.DEFAULT_FRONT_CAMERA
                    currentCamera(session.bindToLifecycle(checkNotNull(owner),selector,preview,analyzer))
                } catch (_:Exception) { currentError() }
            }
        },main)
        onDispose {
            disposed.set(true)
            analyzer.clearAnalyzer()
            provider?.unbind(preview,analyzer)
            background.shutdown()
            currentCamera(null)
        }
    }
}
