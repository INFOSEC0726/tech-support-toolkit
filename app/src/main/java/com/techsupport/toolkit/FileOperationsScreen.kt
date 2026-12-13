package com.techsupport.toolkit

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun FileOperationsScreen(
    page: Modifier, tool: Tool, hindi: Boolean, saved: Boolean,
    back: () -> Unit, toggle: () -> Unit, record: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pdf = pdfOperations[tool.id]
    val remux = remuxOperations[tool.id]
    val operation = pdf ?: remux ?: fileOperations.getValue(tool.id)
    val parameter = when (operation) {
        FileOperation.VideoTrim,FileOperation.AudioTrim -> "Start and end milliseconds (e.g. 1000,3500)"
        FileOperation.Encrypt,FileOperation.Decrypt -> "Password (at least 12 characters)"
        FileOperation.SplitParts -> "Part size (1–64 MiB)"
        FileOperation.Integrity -> "Expected SHA-256"
        FileOperation.PdfRotate -> "Clockwise angle (90, 180 or 270)"
        FileOperation.PdfExtract,FileOperation.PdfReorder,FileOperation.PdfDelete -> "Page numbers or ranges (e.g. 1,3–4)"
        FileOperation.PdfProtect -> "New PDF password"
        FileOperation.PdfUnlock -> "Current owner password"
        FileOperation.PdfMetadata -> "Title, author and subject on three lines"
        else -> null
    }
    fun tr(en: String, hi: String) = if (hindi) hi else en
    var selected by remember { mutableStateOf(emptyList<PickedFile>()) }
    var result by remember { mutableStateOf<OperationResult?>(null) }
    var expected by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var running by remember { mutableStateOf<Job?>(null) }
    var completed by remember { mutableIntStateOf(0) }
    var liveArchive by remember { mutableStateOf<File?>(null) }
    DisposableEffect(Unit) { onDispose { liveArchive?.delete() } }

    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) running = scope.launch {
            try {
                val unique = uris.distinct()
                require(unique.size <= operation.max) { tr("Select at most ${operation.max} files.", "अधिकतम ${operation.max} फ़ाइलें चुनें।") }
                selected = withContext(Dispatchers.IO) { unique.map { fileInfo(context, it) } }
                liveArchive?.delete()
                liveArchive = null
                result = null
                message = null
            } catch (e: CancellationException) { throw e }
            catch (e: IllegalArgumentException) { message = e.message }
            catch (_: Exception) { message = tr("Could not open the selection.", "चुनी गई फ़ाइलें नहीं खोली जा सकीं।") }
            finally { running = null }
        }
    }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(operation.mime ?: "text/plain")) { uri ->
        val current = result
        if (uri != null && current != null) running = scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    checkNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { out ->
                        val archive = current.archive
                        if (archive == null) out.write(current.summary.toByteArray())
                        else archive.inputStream().use { it.copyTo(out) }
                    }
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { message = tr("Could not save the output.", "परिणाम सहेजा नहीं जा सका।") }
            finally { running = null }
        }
    }

    Column(page.verticalScroll(rememberScrollState()).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = back) { Text(tr("‹ Back", "‹ वापस")) }
            TextButton(onClick = toggle) { Text(if (saved) tr("★ Favourite", "★ पसंदीदा") else tr("☆ Favourite", "☆ पसंदीदा")) }
        }
        Mark(tool.category.name, Modifier.size(30.dp), MaterialTheme.colorScheme.primary)
        Text(tr(tool.en, tool.hi), style = MaterialTheme.typography.headlineMedium)
        Text(when (operation) {
            FileOperation.SplitParts -> tr("Split a file into a ZIP of numbered parts.","फ़ाइल के क्रमांकित भागों का ZIP बनाएँ।")
            FileOperation.JoinParts -> tr("Join a ZIP made by File Splitter and verify its checksum.","फ़ाइल स्प्लिटर का ZIP जोड़ें और चेकसम जाँचें।")
            FileOperation.Zip -> tr("Combine documents into one ZIP archive.", "दस्तावेज़ों को एक ZIP संग्रह में जोड़ें।")
            FileOperation.Gzip -> tr("Compress one file into GZIP format.", "एक फ़ाइल को GZIP स्वरूप में संपीड़ित करें।")
            FileOperation.Duplicates -> tr("Group selected files by their SHA-256 content and size.", "चुनी गई फ़ाइलों को SHA-256 और आकार से समूहित करें।")
            FileOperation.Compare -> tr("Compare the contents of two documents using SHA-256.", "SHA-256 से दो दस्तावेज़ों की सामग्री की तुलना करें।")
            FileOperation.Integrity -> tr("Compare a file with an expected SHA-256 checksum.", "अपेक्षित SHA-256 चेकसम से फ़ाइल की तुलना करें।")
            else -> tr("Inspect documents selected from local storage.", "स्थानीय संग्रह से चुने गए दस्तावेज़ों की जानकारी देखें।")
        })
        ElevatedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr("Selected files · ${selected.size}", "चुनी गई फ़ाइलें · ${selected.size}"), style = MaterialTheme.typography.titleMedium)
                selected.forEachIndexed { index, entry ->
                    Text("${index + 1}. ${entry.name}", style = MaterialTheme.typography.bodyMedium)
                }
                FilledTonalButton(onClick = { pick.launch(arrayOf(when { pdf != null -> "application/pdf"; operation == FileOperation.AudioTrim -> "audio/*"; remux != null -> "video/*"; else -> "*/*" })) }, enabled = running == null) {
                    Text(tr("Choose files", "फ़ाइलें चुनें"))
                }
            }
        }
        if (parameter != null) OutlinedTextField(
            expected, { if (it.length <= 2048) expected = it }, Modifier.fillMaxWidth(),
            enabled = running == null, singleLine = operation != FileOperation.PdfMetadata, label = { Text(parameter) }, visualTransformation = if (operation in setOf(FileOperation.PdfProtect,FileOperation.PdfUnlock,FileOperation.Encrypt,FileOperation.Decrypt)) androidx.compose.ui.text.input.PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = running == null && selected.size in operation.min..operation.max, onClick = {
                val files = selected.toList()
                val checksum = if (operation in setOf(FileOperation.PdfExtract,FileOperation.PdfReorder,FileOperation.PdfDelete)) expected.replace('–','-') else expected
                liveArchive?.delete()
                liveArchive = null
                result = null
                completed = 0
                message = null
                running = scope.launch {
                    var temp: File? = null
                    try {
                        val output = withContext(Dispatchers.IO) {
                            if (operation.extension != null) temp = File.createTempFile("toolkit-job-", ".${operation.extension}", context.cacheDir)
                            val worker = coroutineContext
                            val inputs = files.map { file ->
                                FileInput(file.name, context.contentResolver.getType(file.uri), file.size) {
                                    checkNotNull(context.contentResolver.openInputStream(file.uri))
                                }
                            }
                            val progress: (Int)->Unit = { done -> scope.launch { completed = done } }
                            if (remux != null) runMediaRemux(context,files.single().uri,remux,requireNotNull(temp),checksum) { worker.ensureActive() }
                            else if (pdf == null) runFileOperation(operation, inputs, temp, checksum, { worker.ensureActive() },progress)
                            else {
                                com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(context.applicationContext)
                                performPdfOperation(operation,inputs,temp,checksum,context.cacheDir,{ worker.ensureActive() },progress)
                            }
                        }
                        liveArchive = output.archive
                        result = output
                        record()
                    } catch (e: CancellationException) { throw e }
                    catch (e: IllegalArgumentException) { message = e.message }
                    catch (_: Exception) { message = tr("Could not process the selected files.", "चुनी गई फ़ाइलें प्रोसेस नहीं हो सकीं।") }
                    finally {
                        if (temp != liveArchive) temp?.delete()
                        running = null
                    }
                }
            }) { Text(tr("Run tool", "टूल चलाएँ")) }
            if (running != null) OutlinedButton(onClick = { running?.cancel() }) { Text(tr("Cancel", "रद्द करें")) }
        }
        if (running != null) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            if (completed > 0) Text("$completed / ${selected.size}")
        }
        message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        result?.let { output ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Result", "परिणाम"), style = MaterialTheme.typography.titleLarge)
                    SelectionContainer { Text(output.summary) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(enabled = running == null, onClick = { save.launch("toolkit-output.${operation.extension ?: "txt"}") }) {
                            Text(tr("Save output", "नतीजा सहेजें"))
                        }
                        TextButton(enabled = running == null, onClick = {
                            running = scope.launch {
                                try {
                                    val uri = withContext(Dispatchers.IO) {
                                        writeShare(context, operation.extension ?: "txt") { file ->
                                            val archive = output.archive
                                            if (archive == null) file.writeText(output.summary)
                                            else archive.inputStream().use { input -> file.outputStream().use { input.copyTo(it) } }
                                        }
                                    }
                                    shareUri(context, uri, operation.mime ?: "text/plain")
                                } catch (e: CancellationException) { throw e }
                                catch (_: Exception) { message = tr("Could not share output.", "नतीजा साझा नहीं किया जा सका।") }
                                finally { running = null }
                            }
                        }) { Text(tr("Share", "साझा करें")) }
                    }
                }
            }
        }
    }
}
