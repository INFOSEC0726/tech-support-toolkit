package com.techsupport.toolkit

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.media.ExifInterface
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.io.InputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class ImageAction(val id: Int, val en: String, val hi: String, val initial: String, val hint: String)

private val actions = listOf(
    ImageAction(22,"Image Resizer","छवि आकार बदलें","512 512","Width and height in pixels"),
    ImageAction(23,"Image Cropper","छवि काटें","0 0 128 128","Left, top, width and height in preview pixels"),
    ImageAction(24,"Image Rotator","छवि घुमाएँ","90","Clockwise rotation in degrees"),
    ImageAction(25,"Image Format Converter","छवि प्रारूप बदलें","PNG","Output format: PNG, JPEG or WEBP"),
    ImageAction(26,"Image Watermark","छवि वॉटरमार्क","TECH SUPPORT","Watermark text"),
    ImageAction(27,"Image Metadata Remover","छवि मेटाडेटा हटाएँ","","Re-encode visible pixels to PNG without source metadata."),
    ImageAction(29,"Image Color Picker","छवि रंग चुनें","0 0","X and Y in preview pixels"),
    ImageAction(33,"Pixelate Image","छवि पिक्सेलेट करें","12","Block size in pixels"),
    ImageAction(34,"Grayscale Image","श्वेत-श्याम छवि","","Convert colours to grayscale."),
    ImageAction(35,"Brightness Adjustment","चमक बदलें","20","Brightness offset from −255 to 255"),
    ImageAction(36,"Contrast Adjustment","कंट्रास्ट बदलें","1.5","Contrast multiplier from 0 to 4"),
    ImageAction(37,"Image Flipper","छवि पलटें","horizontal","Direction: horizontal or vertical"),
    ImageAction(38,"Image Border Maker","छवि बॉर्डर बनाएँ","12 #104CCA","Border thickness and hex colour")
).associateBy(ImageAction::id)

internal val imageStudioTools = actions.values.map { action ->
    Tool(action.id, action.en, action.hi, Category.Image, emptyList(), FileSpec.ImageStudio, null)
}

internal data class ImageOutput(val bitmap: Bitmap?, val report: String?, val format: String = "PNG") {
    val mime: String get() = if (bitmap == null) "text/plain" else "image/${format.lowercase()}"
    val extension: String get() = if (bitmap == null) "txt" else format.lowercase()
    @Suppress("DEPRECATION")
    fun write(out: java.io.OutputStream) {
        val source = bitmap
        if (source == null) {
            out.write(requireNotNull(report).toByteArray())
            return
        }
        val kind = when (format) {
            "JPEG" -> Bitmap.CompressFormat.JPEG
            "WEBP" -> Bitmap.CompressFormat.WEBP
            else -> Bitmap.CompressFormat.PNG
        }
        if (format == "JPEG" && source.hasAlpha()) {
            val flat = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
            try {
                Canvas(flat).apply { drawColor(Color.WHITE); drawBitmap(source, 0f, 0f, null) }
                check(flat.compress(kind, 92, out))
            } finally { flat.recycle() }
        } else check(source.compress(kind, 92, out))
    }
}

internal fun readStudioImage(open: () -> InputStream): Bitmap {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    open().use { BitmapFactory.decodeStream(it, null, bounds) }
    require(bounds.outWidth > 0 && bounds.outHeight > 0) { "The source is not a supported image." }
    var sample = 1
    while (bounds.outWidth / sample > 2048 || bounds.outHeight / sample > 2048) sample *= 2
    val decoded = open().use {
        requireNotNull(BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }))
    }
    val orientation = try {
        open().use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1) }
    } catch (_: java.io.IOException) { 1 }
    val matrix = Matrix().apply {
        when (orientation) {
            2 -> setScale(-1f, 1f)
            3 -> setRotate(180f)
            4 -> setScale(1f, -1f)
            5 -> { setRotate(90f); postScale(-1f, 1f) }
            6 -> setRotate(90f)
            7 -> { setRotate(-90f); postScale(-1f, 1f) }
            8 -> setRotate(-90f)
        }
    }
    val oriented = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
    if (oriented !== decoded) decoded.recycle()
    return oriented
}

internal fun transformImage(id: Int, input: Bitmap, raw: String): ImageOutput {
    val text = raw.trim()
    val parts = text.split(Regex("[\\s,]+"))
    fun numbers(count: Int): List<Int> {
        require(parts.size == count) { "Enter $count whole numbers." }
        return parts.map { it.toInt() }
    }
    fun matrix(block: Matrix.() -> Unit) =
        Bitmap.createBitmap(input, 0, 0, input.width, input.height, Matrix().apply(block), true)

    fun adjustment(colors: ColorMatrix): Bitmap {
        val result = Bitmap.createBitmap(input.width, input.height, Bitmap.Config.ARGB_8888)
        Canvas(result).drawBitmap(input, 0f, 0f, Paint().apply { colorFilter = ColorMatrixColorFilter(colors) })
        return result
    }

    if (id == 29) {
        val (x,y) = numbers(2)
        require(x in 0 until input.width && y in 0 until input.height) { "The coordinate is outside the preview." }
        return ImageOutput(null, "ARGB: #%08X\nX: %d · Y: %d".format(input.getPixel(x,y),x,y))
    }
    var format = "PNG"
    val image = when (id) {
        22 -> {
            val (w,h) = numbers(2)
            require(w in 1..2048 && h in 1..2048) { "Use dimensions between 1 and 2048 pixels." }
            Bitmap.createScaledBitmap(input,w,h,true)
        }
        23 -> {
            val (x,y,w,h) = numbers(4)
            require(x in 0 until input.width && y in 0 until input.height && w in 1..(input.width-x) && h in 1..(input.height-y)) {
                "The crop must fit inside the preview."
            }
            Bitmap.createBitmap(input,x,y,w,h)
        }
        24 -> {
            val degrees = numbers(1).single()
            require(degrees in -360..360)
            matrix { setRotate(degrees.toFloat()) }
        }
        25 -> {
            format = text.uppercase(java.util.Locale.ROOT)
            require(format in setOf("PNG","JPEG","WEBP")) { "Choose PNG, JPEG or WEBP." }
            input
        }
        26 -> {
            require(text.length in 1..80)
            val output = input.copy(Bitmap.Config.ARGB_8888,true)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = (input.width / 22f).coerceAtLeast(8f)
                setShadowLayer(3f,1f,1f,Color.BLACK)
            }
            val margin = (input.width / 50f).coerceAtLeast(1f)
            val width = paint.measureText(text)
            if (width > input.width - margin * 2) paint.textSize *= ((input.width - margin * 2).coerceAtLeast(1f) / width)
            Canvas(output).drawText(text,margin,(input.height - margin).coerceAtLeast(1f),paint)
            output
        }
        27 -> input
        33 -> {
            val block = numbers(1).single()
            require(block in 2..128)
            val output = Bitmap.createBitmap(input.width,input.height,Bitmap.Config.ARGB_8888)
            val canvas = Canvas(output)
            val paint = Paint()
            for (y in 0 until input.height step block) for (x in 0 until input.width step block) {
                val x2 = minOf(x + block,input.width)
                val y2 = minOf(y + block,input.height)
                paint.color = input.getPixel((x+x2-1)/2,(y+y2-1)/2)
                canvas.drawRect(Rect(x,y,x2,y2),paint)
            }
            output
        }
        34 -> adjustment(ColorMatrix().apply { setSaturation(0f) })
        35,36 -> {
            val number = text.toFloat()
            val isBrightness = id == 35
            require(if (isBrightness) number in -255f..255f else number in 0f..4f)
            val scale = if (isBrightness) 1f else number
            val shift = if (isBrightness) number else 127.5f * (1f-scale)
            adjustment(ColorMatrix(floatArrayOf(scale,0f,0f,0f,shift,0f,scale,0f,0f,shift,0f,0f,scale,0f,shift,0f,0f,0f,1f,0f)))
        }
        37 -> matrix {
            when (text.lowercase(java.util.Locale.ROOT)) {
                "horizontal" -> setScale(-1f,1f)
                "vertical" -> setScale(1f,-1f)
                else -> error("Choose horizontal or vertical.")
            }
        }
        38 -> {
            require(parts.size == 2)
            val border = parts[0].toInt()
            require(border in 1..128)
            val color = Color.parseColor(parts[1])
            val output = Bitmap.createBitmap(input.width+border*2,input.height+border*2,Bitmap.Config.ARGB_8888)
            Canvas(output).apply { drawColor(color); drawBitmap(input,border.toFloat(),border.toFloat(),null) }
            output
        }
        else -> error("Unregistered image operation.")
    }
    return ImageOutput(image,null,format)
}

@Composable
internal fun ImageStudio(page: Modifier, tool: Tool, hindi: Boolean, saved: Boolean, back: () -> Unit, toggle: () -> Unit, record: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val action = actions.getValue(tool.id)
    fun tr(en:String, hi:String) = if (hindi) hi else en
    var source by remember { mutableStateOf<Bitmap?>(null) }
    var name by remember { mutableStateOf("") }
    var option by remember { mutableStateOf(action.initial) }
    var result by remember { mutableStateOf<ImageOutput?>(null) }
    var showOriginal by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf<Job?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) busy = scope.launch {
            try {
                val (info, bitmap) = withContext(Dispatchers.IO) {
                    fileInfo(context,uri) to readStudioImage { checkNotNull(context.contentResolver.openInputStream(uri)) }
                }
                source = bitmap
                name = info.name
                result = null
                showOriginal = false
                message = null
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { message = tr("The selected image could not be decoded.", "चुनी गई छवि नहीं खोली जा सकी।") }
            finally { busy = null }
        }
    }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(result?.mime ?: "image/png")) { uri ->
        val image = result
        if (uri != null && image != null) busy = scope.launch {
            try {
                withContext(Dispatchers.IO) { checkNotNull(context.contentResolver.openOutputStream(uri,"wt")).use(image::write) }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { message = tr("Could not write the output.", "परिणाम सहेजा नहीं जा सका।") }
            finally { busy = null }
        }
    }
    Column(page.verticalScroll(rememberScrollState()).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(),horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = back) { Text(tr("‹ Back", "‹ वापस")) }
            TextButton(onClick = toggle) { Text(if (saved) tr("★ Favourite", "★ पसंदीदा") else tr("☆ Favourite", "☆ पसंदीदा")) }
        }
        Mark("Image", Modifier.size(30.dp), MaterialTheme.colorScheme.primary)
        Text(tr(tool.en,tool.hi), style = MaterialTheme.typography.headlineMedium)
        ElevatedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(name.ifEmpty { tr("Choose a local image", "स्थानीय छवि चुनें") }, style = MaterialTheme.typography.titleMedium)
                source?.let { Text("${it.width} × ${it.height} px · ${tr("Working preview", "कार्य पूर्वावलोकन")}") }
                FilledTonalButton(onClick = { pick.launch(arrayOf("image/*")) }, enabled = busy == null) { Text(tr("Choose image", "छवि चुनें")) }
            }
        }
        val output = result
        val preview = if (showOriginal) source else output?.bitmap ?: source
        if (preview != null) {
            if (output?.bitmap != null) FilterChip(showOriginal,{showOriginal = !showOriginal},label = {
                Text(if (showOriginal) tr("Original","मूल") else tr("Output","परिणाम"))
            })
            Image(preview.asImageBitmap(),tr("Image preview","छवि पूर्वावलोकन"),Modifier.fillMaxWidth().heightIn(max = 290.dp))
        }
        if (action.initial.isNotEmpty()) {
            OutlinedTextField(option,{ if (it.length <= 80) option = it },Modifier.fillMaxWidth(),enabled = busy == null,
                label = { Text(action.hint) },singleLine = true)
        } else Text(action.hint)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = source != null && busy == null,onClick = {
                val bitmap = source ?: return@Button
                val argument = option
                busy = scope.launch {
                    message = null
                    try {
                        result = withContext(Dispatchers.Default) { transformImage(tool.id,bitmap,argument) }
                        showOriginal = false
                        record()
                    } catch (e: CancellationException) { throw e }
                    catch (_: Exception) { message = tr("Check the value and the preview dimensions.", "मान और पूर्वावलोकन आकार की जाँच करें।") }
                    finally { busy = null }
                }
            }) { Text(tr("Apply", "लागू करें")) }
            if (busy != null) OutlinedButton(onClick = { busy?.cancel() }) { Text(tr("Cancel","रद्द करें")) }
        }
        if (busy != null) LinearProgressIndicator(Modifier.fillMaxWidth())
        message?.let { Text(it,color = MaterialTheme.colorScheme.error) }
        if (output != null) {
            output.report?.let { SelectionContainer { Text(it) } }
            output.bitmap?.let { Text("${it.width} × ${it.height} px · ${output.format}") }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { save.launch("toolkit-image.${output.extension}") }, enabled = busy == null) { Text(tr("Save output","नतीजा सहेजें")) }
                TextButton(enabled = busy == null,onClick = {
                    busy = scope.launch {
                        try {
                            val uri = withContext(Dispatchers.IO) {
                                writeShare(context,output.extension) { file -> file.outputStream().use(output::write) }
                            }
                            shareUri(context,uri,output.mime)
                        } catch (e: CancellationException) { throw e }
                        catch (_: Exception) { message = tr("Could not share output.", "नतीजा साझा नहीं किया जा सका।") }
                        finally { busy = null }
                    }
                }) { Text(tr("Share", "साझा करें")) }
            }
        }
    }
}
