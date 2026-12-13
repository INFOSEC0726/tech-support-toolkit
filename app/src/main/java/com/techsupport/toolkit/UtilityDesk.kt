package com.techsupport.toolkit

import android.os.Build
import android.os.SystemClock
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.delay
import java.util.Locale
import java.util.UUID

internal val deskTools = listOf(
    Triple(145,"Stopwatch","स्टॉपवॉच"),
    Triple(146,"Countdown Timer","काउंटडाउन टाइमर"),
    Triple(147,"Notes","नोट्स"),
    Triple(148,"To-Do List","कार्य सूची"),
    Triple(150,"Device Information","डिवाइस जानकारी")
).map { (id,en,hi) -> Tool(id,en,hi,Category.Utility,emptyList(),FileSpec.UtilityDesk,null) }

internal data class DeskEntry(val id:String,val text:String,val done:Boolean=false)

internal fun elapsedTime(accumulated:Long, started:Long?, now:Long):Long =
    accumulated + (started?.let { (now-it).coerceAtLeast(0L) } ?: 0L)

internal fun remainingTime(duration:Long, elapsed:Long):Long = (duration-elapsed).coerceAtLeast(0L)

private val gson=Gson()
private val entryType=object:TypeToken<List<DeskEntry>>(){}.type
internal fun serializeDesk(items:List<DeskEntry>):String = gson.toJson(items,entryType)
internal fun deserializeDesk(value:String):List<DeskEntry> = gson.fromJson<List<DeskEntry>>(value,entryType).orEmpty()

internal fun deviceDescription(brand:String, model:String, release:String, api:Int, abis:List<String>):String =
    "$brand $model\nAndroid $release · API $api\nCPU architectures: ${abis.joinToString(", ")}"

@Composable internal fun UtilityDesk(page:Modifier,tool:Tool,hindi:Boolean,saved:Boolean,back:()->Unit,toggle:()->Unit,record:()->Unit) {
    fun tr(en:String,hi:String)=if(hindi) hi else en
    Column(page.verticalScroll(rememberScrollState()).padding(bottom=24.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
            TextButton(onClick=back){Text(tr("‹ Back","‹ वापस"))}
            TextButton(onClick=toggle){Text(if(saved) tr("★ Favourite","★ पसंदीदा") else tr("☆ Favourite","☆ पसंदीदा"))}
        }
        Mark("Utility",Modifier.size(32.dp),MaterialTheme.colorScheme.primary)
        Text(tr(tool.en,tool.hi),style=MaterialTheme.typography.headlineMedium)
        when(tool.id) {
            145,146 -> ClockDesk(tool.id==146,hindi,record)
            147,148 -> LocalListDesk(tool.id==148,hindi,record)
            150 -> ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Text(tr("Device and operating system","डिवाइस और ऑपरेटिंग सिस्टम"),style=MaterialTheme.typography.titleMedium)
                    SelectionContainer {
                        Text(deviceDescription(Build.MANUFACTURER,Build.MODEL,Build.VERSION.RELEASE,Build.VERSION.SDK_INT,Build.SUPPORTED_ABIS.toList()))
                    }
                    LaunchedEffect(Unit) { record() }
                }
            }
        }
    }
}

@Composable private fun ClockDesk(countdown:Boolean,hindi:Boolean,record:()->Unit) {
    fun tr(en:String,hi:String)=if(hindi) hi else en
    var seconds by rememberSaveable { mutableStateOf("60") }
    var duration by rememberSaveable { mutableLongStateOf(60_000L) }
    var previous by rememberSaveable { mutableLongStateOf(0L) }
    var started by rememberSaveable { mutableStateOf<Long?>(null) }
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var finished by rememberSaveable { mutableStateOf(false) }
    var invalid by remember { mutableStateOf(false) }
    LaunchedEffect(started) {
        while(started!=null) {
            now=SystemClock.elapsedRealtime()
            if(countdown && remainingTime(duration,elapsedTime(previous,started,now))==0L) {
                previous=duration
                started=null
                finished=true
            } else delay(100)
        }
    }
    val elapsed=elapsedTime(previous,started,now)
    val display=if(countdown) remainingTime(duration,elapsed) else elapsed
    if(countdown) OutlinedTextField(seconds,{ if(it.length<=5) { seconds=it;invalid=false } },Modifier.fillMaxWidth(),
        enabled=started==null && previous==0L,singleLine=true,isError=invalid,label={Text(tr("Seconds (1–86400)","सेकंड (1–86400)"))})
    ElevatedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(24.dp),horizontalAlignment=Alignment.CenterHorizontally) {
            Text(String.format(Locale.ROOT,"%02d:%02d:%02d.%d",display/3_600_000,display/60_000%60,display/1000%60,display%1000/100),
                style=MaterialTheme.typography.displaySmall,fontWeight=FontWeight.Bold)
            if(finished) Text(tr("Time is up","समय पूरा"),color=MaterialTheme.colorScheme.primary)
        }
    }
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        Button(onClick={
            val tick=SystemClock.elapsedRealtime()
            if(started!=null) {
                previous=elapsedTime(previous,started,tick)
                started=null
            } else {
                if(countdown && (previous==0L || finished)) {
                    val value=seconds.toIntOrNull()
                    if(value==null || value !in 1..86400) { invalid=true;return@Button }
                    duration=value*1000L
                    previous=0
                    finished=false
                }
                now=tick
                started=tick
                record()
            }
        }) { Text(if(started!=null) tr("Pause","रोकें") else tr("Start","शुरू करें")) }
        OutlinedButton(onClick={started=null;previous=0;finished=false;invalid=false}) { Text(tr("Reset","रीसेट")) }
    }
}

@Composable private fun LocalListDesk(todo:Boolean,hindi:Boolean,record:()->Unit) {
    fun tr(en:String,hi:String)=if(hindi) hi else en
    val context=LocalContext.current
    val store=remember { context.getSharedPreferences("local_toolkit_entries", ContextMode) }
    val key=if(todo) "tasks" else "notes"
    var items by remember { mutableStateOf(runCatching { deserializeDesk(store.getString(key,"[]").orEmpty()) }.getOrDefault(emptyList())) }
    var draft by rememberSaveable { mutableStateOf("") }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var delete by remember { mutableStateOf<DeskEntry?>(null) }
    fun update(next:List<DeskEntry>) { items=next;store.edit().putString(key,serializeDesk(next)).apply();record() }

    OutlinedTextField(draft,{if(it.length<=4096) draft=it},Modifier.fillMaxWidth(),
        label={Text(if(todo) tr("Task","कार्य") else tr("Note","नोट"))},maxLines=5)
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        Button(enabled=draft.isNotBlank() && (editing!=null || items.size<100),onClick={
            val id=editing
            val value=draft.trim()
            update(if(id==null) listOf(DeskEntry(UUID.randomUUID().toString(),value))+items else items.map { if(it.id==id) it.copy(text=value) else it })
            draft=""
            editing=null
        }) { Text(if(editing!=null) tr("Save changes","बदलाव सहेजें") else tr("Add","जोड़ें")) }
        if(editing!=null) TextButton(onClick={editing=null;draft=""}) {Text(tr("Cancel","रद्द करें"))}
    }
    if(items.isEmpty()) Text(if(todo) tr("No tasks yet.","अभी कोई कार्य नहीं है।") else tr("No notes yet.","अभी कोई नोट नहीं है।"))
    items.forEach { entry ->
        key(entry.id) {
            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        if(todo) Checkbox(entry.done,{done -> update(items.map { if(it.id==entry.id) it.copy(done=done) else it })})
                        SelectionContainer { Text(entry.text) }
                    }
                    Row {
                        TextButton(onClick={editing=entry.id;draft=entry.text}) {Text(tr("Edit","संपादित करें"))}
                        TextButton(onClick={delete=entry}) {Text(tr("Delete","हटाएँ"))}
                    }
                }
            }
        }
    }
    delete?.let { entry ->
        AlertDialog(onDismissRequest={delete=null},title={Text(tr("Delete this item?","यह आइटम हटाएँ?"))},
            confirmButton={TextButton(onClick={
                update(items.filterNot { it.id==entry.id })
                if(editing==entry.id) { editing=null;draft="" }
                delete=null
            }){Text(tr("Delete","हटाएँ"))}},dismissButton={TextButton(onClick={delete=null}){Text(tr("Cancel","रद्द करें"))}})
    }
}

private const val ContextMode=android.content.Context.MODE_PRIVATE
