package com.techsupport.toolkit

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.findViewTreeLifecycleOwner
import java.util.Locale

internal val speechTools=listOf(
    Tool(93,"Offline Text to Speech","ऑफ़लाइन टेक्स्ट से आवाज़",Category.Text,emptyList(),FileSpec.Speech,null),
    Tool(94,"Offline Speech to Text","ऑफ़लाइन आवाज़ से टेक्स्ट",Category.Text,emptyList(),FileSpec.Speech,null)
)

@Composable internal fun SpeechDesk(page:Modifier,tool:Tool,hindi:Boolean,saved:Boolean,back:()->Unit,toggle:()->Unit,record:()->Unit) {
    fun tr(en:String,hi:String)=if(hindi) hi else en
    var hindiSpeech by rememberSaveable { mutableStateOf(hindi) }
    val tag=if(hindiSpeech) "hi-IN" else "en-IN"
    Column(page.verticalScroll(rememberScrollState()).padding(bottom=24.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
            TextButton(onClick=back) {Text(tr("‹ Back","‹ वापस"))}
            TextButton(onClick=toggle) {Text(if(saved) tr("★ Favourite","★ पसंदीदा") else tr("☆ Favourite","☆ पसंदीदा"))}
        }
        Mark("Text",Modifier.size(30.dp),MaterialTheme.colorScheme.primary)
        Text(tr(tool.en,tool.hi),style=MaterialTheme.typography.headlineMedium)
        Text(tr("Uses an offline language pack already installed on this device.","यह डिवाइस पर पहले से मौजूद ऑफ़लाइन भाषा पैक का उपयोग करता है।"))
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            FilterChip(!hindiSpeech,{hindiSpeech=false},label={Text("English")})
            FilterChip(hindiSpeech,{hindiSpeech=true},label={Text("हिन्दी")})
        }
        if(tool.id==93) PlayerDesk(tag,hindi,record) else RecognitionDesk(tag,hindi,record)
    }
}

@Composable private fun PlayerDesk(tag:String,hindi:Boolean,record:()->Unit) {
    val context=LocalContext.current
    val owner=LocalView.current.findViewTreeLifecycleOwner()
    val main=remember(context) { ContextCompat.getMainExecutor(context) }
    fun tr(en:String,hi:String)=if(hindi) hi else en
    var text by rememberSaveable { mutableStateOf("") }
    var engine by remember { mutableStateOf<TextToSpeech?>(null) }
    var ready by remember { mutableStateOf(false) }
    var requested by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    if(requested) DisposableEffect(context,owner) {
        var closed=false
        val instance=TextToSpeech(context.applicationContext) { status ->
            main.execute {
                if(!closed) {
                    ready=status==TextToSpeech.SUCCESS
                    if(!ready) message=tr("The device has no available speech engine.","डिवाइस पर वाणी इंजन उपलब्ध नहीं है।")
                }
            }
        }
        engine=instance
        val observer=LifecycleEventObserver { _, event -> if(event==Lifecycle.Event.ON_STOP) instance.stop() }
        owner?.lifecycle?.addObserver(observer)
        onDispose {
            closed=true
            owner?.lifecycle?.removeObserver(observer)
            instance.stop()
            instance.shutdown()
            ready=false
            engine=null
        }
    }
    OutlinedTextField(text,{if(it.length<=4000) text=it},Modifier.fillMaxWidth(),label={Text(tr("Text to read","पढ़ने के लिए पाठ"))},minLines=3,maxLines=8)
    if(!requested) Button(onClick={requested=true}) {Text(tr("Load offline voices","ऑफ़लाइन आवाज़ें लोड करें"))}
    else Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        Button(enabled=ready && text.isNotBlank(),onClick={
            val tts=engine ?: return@Button
            val language=Locale.forLanguageTag(tag)
            val voice=tts.voices.orEmpty().filter { !it.isNetworkConnectionRequired && it.locale.language==language.language }
                .maxByOrNull { (if(it.locale.country==language.country) 1000 else 0)+it.quality }
            message=if(voice==null || tts.setVoice(voice)!=TextToSpeech.SUCCESS) {
                tr("No installed offline voice for this language.","इस भाषा की ऑफ़लाइन आवाज़ इंस्टॉल नहीं है।")
            } else if(tts.speak(text,TextToSpeech.QUEUE_FLUSH,null,"toolkit-speech")!=TextToSpeech.SUCCESS) {
                tr("The voice could not read this text.","यह पाठ पढ़ा नहीं जा सका।")
            } else { record();null }
        }) {Text(tr("Read aloud","पाठ सुनें"))}
        OutlinedButton(enabled=ready,onClick={engine?.stop()}) {Text(tr("Stop","रोकें"))}
    }
    message?.let { Text(it,color=MaterialTheme.colorScheme.error) }
}

@Composable private fun RecognitionDesk(tag:String,hindi:Boolean,record:()->Unit) {
    val context=LocalContext.current
    val owner=LocalView.current.findViewTreeLifecycleOwner()
    fun tr(en:String,hi:String)=if(hindi) hi else en
    val available=remember(context) { Build.VERSION.SDK_INT>=31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(context) }
    var active by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var recognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }
    val latestRecord by rememberUpdatedState(record)
    fun start() { message=null;text="";active=true }
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if(granted) start() else message=tr("Microphone permission was declined.","माइक्रोफ़ोन की अनुमति नहीं मिली।")
    }
    if(active && Build.VERSION.SDK_INT>=31) DisposableEffect(context,owner,tag) {
        val device=runCatching { SpeechRecognizer.createOnDeviceSpeechRecognizer(context) }.getOrNull()
        recognizer=device
        var closed=false
        if(device==null) { active=false;message=tr("The on-device recognizer is unavailable.","डिवाइस पर ऑफ़लाइन पहचान उपलब्ध नहीं है।") }
        else {
            device.setRecognitionListener(object:RecognitionListener {
                override fun onReadyForSpeech(params:Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB:Float) {}
                override fun onBufferReceived(buffer:ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onEvent(eventType:Int,params:Bundle?) {}
                override fun onPartialResults(partialResults:Bundle?) {
                    if(!closed) text=partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                }
                override fun onError(error:Int) {
                    if(closed) return
                    active=false
                    message=tr("Recognition stopped. Check that the offline language pack is installed and speak clearly.",
                        "पहचान रुक गई। ऑफ़लाइन भाषा पैक जाँचें और स्पष्ट बोलें।")
                }
                override fun onResults(results:Bundle?) {
                    if(closed) return
                    active=false
                    text=results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                    if(text.isNotBlank()) latestRecord() else message=tr("No words were recognised.","कोई शब्द पहचाना नहीं गया।")
                }
            })
            val intent=Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE,tag)
                .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true)
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true)
            runCatching { device.startListening(intent) }.onFailure {
                active=false
                message=tr("The microphone session could not start.","माइक्रोफ़ोन सत्र शुरू नहीं हो सका।")
            }
        }
        val observer=LifecycleEventObserver { _, event -> if(event==Lifecycle.Event.ON_STOP) active=false }
        owner?.lifecycle?.addObserver(observer)
        onDispose {
            closed=true
            owner?.lifecycle?.removeObserver(observer)
            device?.cancel()
            device?.destroy()
            recognizer=null
        }
    }
    if(!available) Text(tr("Requires Android 12 or later and an installed on-device recognizer.","Android 12 या नया संस्करण और इंस्टॉल की गई ऑफ़लाइन पहचान आवश्यक है।"))
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        Button(enabled=available && !active,onClick={
            if(ContextCompat.checkSelfPermission(context,Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED) start()
            else permission.launch(Manifest.permission.RECORD_AUDIO)
        }) {Text(tr("Start listening","सुनना शुरू करें"))}
        if(active) OutlinedButton(onClick={recognizer?.stopListening()}) {Text(tr("Finish","पूरा करें"))}
    }
    if(active) LinearProgressIndicator(Modifier.fillMaxWidth())
    if(text.isNotBlank()) {
        SelectionContainer { Text(text) }
        TextButton(onClick={
            context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Speech transcript",text))
        }) {Text(tr("Copy transcript","पाठ कॉपी करें"))}
    }
    message?.let { Text(it,color=MaterialTheme.colorScheme.error) }
}
