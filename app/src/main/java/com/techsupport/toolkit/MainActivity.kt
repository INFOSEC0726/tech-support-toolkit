package com.techsupport.toolkit

import android.content.Intent
import android.graphics.Bitmap
import androidx.core.view.WindowCompat
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val updates = PlayUpdates(this)
        setContent { Toolkit(updates,window) }
    }
}

private val navy=Color(0xFF08152B)
private val gold=Color(0xFFFFD477)
private val afternoon=lightColorScheme(
    primary=Color(0xFF104CCA), onPrimary=Color.White, background=Color(0xFFF5F7FC),
    surface=Color(0xFFFCFDFF), onSurface=Color(0xFF0F213B), surfaceVariant=Color(0xFFE7EEFB),
    secondaryContainer=Color(0xFFD9E6FF), onSecondaryContainer=Color(0xFF102446), surfaceContainer=Color(0xFFE9EFFA), surfaceContainerLow=Color(0xFFF4F7FD)
)
private val midnight=darkColorScheme(
    primary=Color(0xFFADC6FF), background=navy, surface=Color(0xFF11233E),
    onSurface=Color(0xFFE8EEFF), surfaceVariant=Color(0xFF223755),
    secondaryContainer=Color(0xFF203D6A), onSecondaryContainer=Color(0xFFDFE9FF), surfaceContainer=Color(0xFF132743), surfaceContainerLow=Color(0xFF152944)
)

@Composable
private fun Toolkit(updates: PlayUpdates, window: android.view.Window) {
    val context=LocalContext.current
    val prefs=remember { context.getSharedPreferences("toolkit",0) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var about by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("") }
    var hindi by rememberSaveable { mutableStateOf(prefs.getBoolean("hi",false)) }
    var theme by rememberSaveable { mutableIntStateOf(prefs.getInt("theme",0)) }
    var favorites by remember { mutableStateOf(prefs.getStringSet("star",emptySet()).orEmpty().toSet()) }
    var history by remember { mutableStateOf(prefs.getString("history","").orEmpty().split(',').mapNotNull(String::toIntOrNull)) }
    var clearHistory by remember { mutableStateOf(false) }
    var splash by rememberSaveable { mutableStateOf(true) }
    fun tr(en:String,hi:String)=if(hindi) hi else en
    fun toggle(id:Int) {
        val key=id.toString()
        favorites=if(key in favorites) favorites-key else favorites+key
        prefs.edit().putStringSet("star",favorites).apply()
    }
    val systemDark=isSystemInDarkTheme()
    val inDark = theme==2 || theme==0 && systemDark
    SideEffect {
        WindowCompat.getInsetsController(window,window.decorView).apply {
            isAppearanceLightStatusBars=!inDark && !splash
            isAppearanceLightNavigationBars=!inDark && !splash
        }
    }
    MaterialTheme(colorScheme=if(inDark) midnight else afternoon) {
        if(splash) {
            BrandedEntrance { splash=false }
            return@MaterialTheme
        }
        val tool=toolByRoute[toolRoute(selected)]
        BackHandler(tool!=null || tab!=0) { if(tool!=null) selected=0 else if(about) about=false else tab=0 }
        val tabs=listOf(tr("Home","होम"),tr("Explore","खोजें"),tr("Favourites","पसंदीदा"),tr("History","इतिहास"),tr("Settings","सेटिंग"))
        Scaffold(bottomBar={
            if(tool==null) NavigationBar(containerColor=MaterialTheme.colorScheme.surfaceContainer) {
                tabs.forEachIndexed { index,label ->
                    NavigationBarItem(selected=tab==index,onClick={ tab=index; about=false },icon={ Mark(listOf("Home","Explore","Saved","History","Settings")[index]) },label={ Text(label,maxLines=1) })
                }
            }
        }) { padding ->
            Box(Modifier.fillMaxSize().padding(padding),contentAlignment=Alignment.TopCenter) {
                val page=Modifier.widthIn(max=840.dp).fillMaxSize().padding(horizontal=20.dp)
                if(tool!=null) {
                    key(tool.id,hindi) {
                        val record = {
                            history=(listOf(tool.id)+history.filterNot { it==tool.id }).take(40)
                            prefs.edit().putString("history",history.joinToString(",")).apply()
                        }
                        if(tool.file==FileSpec.Operations) FileOperationsScreen(page,tool,hindi,tool.id.toString() in favorites,{selected=0},{toggle(tool.id)},record)
                        else if(tool.file==FileSpec.Speech) SpeechDesk(page,tool,hindi,tool.id.toString() in favorites,{selected=0},{toggle(tool.id)},record)
                        else if(tool.file==FileSpec.UtilityDesk) UtilityDesk(page,tool,hindi,tool.id.toString() in favorites,{selected=0},{toggle(tool.id)},record)
                        else if(tool.file==FileSpec.Scanner) CodeScanner(page,tool,hindi,tool.id.toString() in favorites,{selected=0},{toggle(tool.id)},record)
                        else if(tool.file==FileSpec.ImageStudio) ImageStudio(page,tool,hindi,tool.id.toString() in favorites,{selected=0},{toggle(tool.id)},record)
                        else if(tool.file!=null) FileWorkspace(page,tool,hindi,tool.id.toString() in favorites,{selected=0},{toggle(tool.id)},record)
                        else ToolScreen(page,tool,hindi,tool.id.toString() in favorites,{selected=0},{toggle(tool.id)},record)
                    }
                } else if(tab==4) {
                    Column(page.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(14.dp)) {
                        BrandHeader()
                        Text(if(about) tr("About the application","ऐप के बारे में") else tr("Settings","सेटिंग"),style=MaterialTheme.typography.headlineMedium)
                        if(!about) {
                        Text(tr("Appearance","दिखावट"),style=MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            listOf(tr("System","सिस्टम"),tr("Light","हल्का"),tr("Dark","गहरा")).forEachIndexed { index,label ->
                                FilterChip(selected=theme==index,onClick={ theme=index; prefs.edit().putInt("theme",index).apply() },label={ Text(label) })
                            }
                        }
                        Text(tr("Language","भाषा"),style=MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            listOf("English","हिन्दी").forEachIndexed { index,label ->
                                FilterChip(selected=hindi==(index==1),onClick={ hindi=index==1; prefs.edit().putBoolean("hi",hindi).apply() },label={ Text(label) })
                            }
                        }
                        OutlinedButton(onClick={ clearHistory=true },enabled=history.isNotEmpty()) { Text(tr("Clear history","इतिहास मिटाएँ")) }
                        TextButton(onClick={ about=true }) { Text(tr("About the application","ऐप के बारे में")) }
                        } else {
                            TextButton(onClick={ about=false }) { Text(tr("Back to settings","सेटिंग पर वापस")) }
                        }
                        UpdatePanel(updates,hindi,controls=true)
                        HorizontalDivider()
                        Text(tr("Privacy policy","गोपनीयता नीति"),style=MaterialTheme.typography.titleLarge)
                        Text(tr("Tools process input on your device. Settings, favourites and IDs of successful runs are stored locally. Saving and sharing happen when you choose an Android app or document location.","टूल आपके डिवाइस पर इनपुट संसाधित करते हैं। सेटिंग, पसंदीदा और सफल टूल के आईडी स्थानीय रूप से संग्रहीत होते हैं। आप Android ऐप या दस्तावेज़ स्थान चुनकर परिणाम सहेज या साझा कर सकते हैं।"))
                        Text(tr("Updated 12 December 2026","12 दिसंबर 2026 को अपडेट किया गया"))
                        Text("Developed by TECH SUPPORT\nFounder & CEO: Sonpal Singh\nESTD. 2024\ntech.techsupportedu.in\ninfo@techsupportedu.in\nsupport@techsupportedu.in")
                        Spacer(Modifier.height(16.dp))
                    }
                } else {
                    val visible=when(tab) {
                        2 -> tools.filter { it.id.toString() in favorites }
                        3 -> history.mapNotNull { id -> tools.find { it.id==id } }
                        else -> tools.filter {
                            (category.isEmpty() || category==it.category.name) &&
                                matchesSearch(it,query)
                        }
                    }
                    LazyColumn(page,verticalArrangement=Arrangement.spacedBy(10.dp),contentPadding=PaddingValues(bottom=20.dp)) {
                        item { BrandHeader(hindi=hindi,onSettings={ tab=4 }, onTheme={ theme=(theme+1)%3; prefs.edit().putInt("theme",theme).apply() }) }
                        if(tab==0) item { UpdatePanel(updates,hindi,controls=false) }
                        if(tab==0) item { ToolkitHero(hindi, tools.count { it.engineEvidence != EngineEvidence.Pending }) }
                        if(tab<=1) {
                            item {
                                TextField(query,{ query=it },Modifier.fillMaxWidth(),singleLine=true,
                                    placeholder={ Text(tr("Search tools","टूल खोजें")) },
                                    shape=RoundedCornerShape(16.dp),
                                    colors=TextFieldDefaults.colors(
                                        focusedContainerColor=MaterialTheme.colorScheme.surfaceVariant,
                                        unfocusedContainerColor=MaterialTheme.colorScheme.surfaceVariant,
                                        focusedIndicatorColor=Color.Transparent,unfocusedIndicatorColor=Color.Transparent
                                    ),
                                    leadingIcon={ Mark("Search") },
                                    trailingIcon=if(query.isNotEmpty()) ({ TextButton(onClick={query=""}) { Text(tr("Clear","मिटाएँ")) } }) else null)
                            }
                            item {
                                Row(Modifier.fillMaxWidth().verticalPadding().then(Modifier),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                                    var expanded by remember { mutableStateOf(false) }
                                    FilterChip(selected=category.isNotEmpty(),onClick={ expanded=true },label={
                                        val current=Category.entries.find { it.name==category }
                                        Text(current?.let { tr(it.en,it.hi) } ?: tr("All categories","सभी श्रेणियाँ"))
                                    })
                                    DropdownMenu(expanded=expanded,onDismissRequest={ expanded=false }) {
                                        DropdownMenuItem(text={ Text(tr("All categories","सभी श्रेणियाँ")) },onClick={category="";expanded=false})
                                        Category.entries.forEach { entry ->
                                            DropdownMenuItem(text={ Text(tr(entry.en,entry.hi)) },onClick={category=entry.name;expanded=false})
                                        }
                                    }
                                }
                            }
                        }
                        if(tab==0 && query.isBlank() && category.isEmpty()) {
                            item { ToolRail(tr("Quick actions","त्वरित कार्रवाइयाँ"), listOf(56,22,101,141).mapNotNull { id -> tools.find { it.id==id } },hindi) { selected=it } }
                            item { ToolRail(tr("Favourite tools","पसंदीदा टूल"),tools.filter { it.id.toString() in favorites }.take(8),hindi) { selected=it } }
                            item { ToolRail(tr("Recently used","हाल में उपयोग किए गए"),history.take(6).mapNotNull { id -> tools.find { it.id==id } },hindi) { selected=it } }
                            item { ToolRail(tr("Popular utilities","लोकप्रिय टूल"),listOf(71,143,123,149).mapNotNull { id -> tools.find { it.id==id } },hindi) { selected=it } }
                        }
                        if(tab<=1 && query.isBlank()) item {
                            val counts = tools.groupingBy { it.category }.eachCount()
                            val open: (Category) -> Unit = { group -> category=group.name; tab=1 }
                            if(tab==0) CategoryGrid(hindi,{ group -> counts[group] ?: 0 },open)
                            else CategoryRail(hindi,{ group -> counts[group] ?: 0 },open)
                        }
                        item { Text(if(tab==0) tr("All tools","सभी टूल") else tabs[tab],style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold) }
                        if(visible.isEmpty()) item {
                            Text(when(tab) {
                                2 -> tr("Tap the star on any tool to save it here.","किसी टूल को यहाँ रखने के लिए तारे पर टैप करें।")
                                3 -> tr("Successful tool runs will appear here.","सफल टूल यहाँ दिखाई देंगे।")
                                else -> tr("No tools match your search.","खोज से कोई टूल नहीं मिला।")
                            },Modifier.padding(vertical=20.dp))
                        }
                        items(visible,key={ it.id }) { item ->
                            Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)) {
                                Row(Modifier.fillMaxWidth().padding(horizontal=12.dp),verticalAlignment=Alignment.CenterVertically) {
                                    Row(Modifier.weight(1f).clickable { selected=item.id }.padding(vertical=12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)) {
                                        Box(Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(MaterialTheme.colorScheme.surfaceVariant),contentAlignment=Alignment.Center) { Mark(item.vectorIcon,color=MaterialTheme.colorScheme.primary) }
                                        Column {
                                            Text(tr(item.en,item.hi),style=MaterialTheme.typography.titleMedium)
                                            Text(tr(item.category.en,item.category.hi),style=MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                    TextButton(onClick={ toggle(item.id) }) {
                                        Text(if(item.id.toString() in favorites) "★" else "☆",style=MaterialTheme.typography.titleLarge)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        UpdateOffer(updates,hindi)
        if(clearHistory) AlertDialog(onDismissRequest={ clearHistory=false },title={ Text(tr("Clear tool history?","टूल का इतिहास मिटाएँ?")) },
            confirmButton={ TextButton(onClick={ history=emptyList();prefs.edit().remove("history").apply();clearHistory=false }) { Text(tr("Clear","मिटाएँ")) } },
            dismissButton={ TextButton(onClick={ clearHistory=false }) { Text(tr("Cancel","रद्द करें")) } })
    }
}

private fun Modifier.verticalPadding() = padding(vertical=2.dp)

@Composable
private fun BrandHeader(hindi:Boolean=false,onSettings: (() -> Unit)? = null, onTheme: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical=12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
        Image(painterResource(R.drawable.brand_mark),null,Modifier.size(44.dp))
        Column(Modifier.weight(1f)) {
            Text("TECH SUPPORT",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.ExtraBold)
            Text("TOOLKIT",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.primary)
        }
        onTheme?.let { IconButton(onClick=it,modifier=Modifier.semantics { contentDescription=if(hindi) "थीम बदलें" else "Cycle appearance" }) { Mark("Theme") } }
        onSettings?.let { IconButton(onClick=it,modifier=Modifier.semantics { contentDescription=if(hindi) "सेटिंग खोलें" else "Open settings" }) { Mark("Settings") } }
    }
}

@Composable
private fun ToolScreen(page:Modifier,tool:Tool,hindi:Boolean,saved:Boolean,back:()->Unit,toggle:()->Unit,record:()->Unit) {
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    fun tr(en:String,hi:String)=if(hindi) hi else en
    val inputs=remember { mutableStateListOf(*Array(tool.fields.size){""}) }
    var output by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val isCode=tool.id==141 || tool.id==143
    var drawing by remember { mutableStateOf<Bitmap?>(null) }
    val mime=if(isCode) "image/png" else "text/plain"
    val imports=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if(uri!=null && inputs.isNotEmpty()) scope.launch {
            try {
                val imported=withContext(Dispatchers.IO) {
                    checkNotNull(context.contentResolver.openInputStream(uri)).use { stream ->
                        val out=java.io.ByteArrayOutputStream()
                        val buffer=ByteArray(8192)
                        while(true) {
                            val count=stream.read(buffer)
                            if(count<0) break
                            require(out.size()+count<=131_072)
                            out.write(buffer,0,count)
                        }
                        out.toByteArray().decodeToString(throwOnInvalidSequence=true).removePrefix("\uFEFF")
                            .also { require(it.length<=32_768) }
                    }
                }
                inputs[0]=imported;output=null;error=null
            } catch (cancel:kotlinx.coroutines.CancellationException) { throw cancel }
            catch (_:Exception) { error=tr("Choose a UTF-8 text file up to 32,768 characters.","32,768 वर्ण तक की UTF-8 पाठ फ़ाइल चुनें।") }
        }
    }
    val save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(mime)) { uri ->
        val value=output
        val bitmap=drawing
        if(uri!=null && value!=null) scope.launch {
            try {
                withContext(Dispatchers.IO) { checkNotNull(context.contentResolver.openOutputStream(uri,"wt")).use { if(bitmap==null) it.write(value.toByteArray()) else check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) } }
            } catch (e:java.io.IOException) { error=tr("Could not save this result.","परिणाम सहेजा नहीं जा सका।") }
            catch (e:SecurityException) { error=tr("Could not access this location.","स्थान तक पहुँच नहीं मिली।") }
            catch (e:IllegalStateException) { error=tr("Could not open this location.","स्थान खोला नहीं जा सका।") }
        }
    }
    Column(page.verticalScroll(rememberScrollState()).padding(bottom=20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
            TextButton(onClick=back) { Text(tr("‹ Back","‹ वापस")) }
            TextButton(onClick=toggle) { Text(if(saved) tr("★ Saved","★ पसंदीदा") else tr("☆ Save tool","☆ पसंदीदा बनाएँ")) }
        }
        Text(tr(tool.category.en,tool.category.hi),color=MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.labelLarge)
        Text(tr(tool.en,tool.hi),style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold)
        if(tool.id in 119..120) Text(tr("Base64 converts the representation of text. It provides no encryption.","बेस64 पाठ का स्वरूप बदलता है। यह एन्क्रिप्शन नहीं है।"))
        if(tool.category==Category.Text && inputs.isNotEmpty()) {
            FilledTonalButton(onClick={imports.launch(arrayOf("text/*"))},enabled=!busy) { Text(tr("Import text file","पाठ फ़ाइल आयात करें")) }
        }
        tool.fields.forEachIndexed { index, field ->
            OutlinedTextField(inputs[index],{ if(it.length<=if(tool.id==83 && index==0) 180_000 else 32_768) { inputs[index]=it; output=null;error=null } },
                Modifier.fillMaxWidth(),enabled=!busy,label={ Text(tr(field.en,field.hi)) },maxLines=6,
                visualTransformation=if(tool.id==72 || tool.id in 82..83 && index==1) PasswordVisualTransformation() else VisualTransformation.None)
        }
        if(tool.id in 82..83) Text(tr("Keep the password safe. It is required to recover the original text.","पासवर्ड सुरक्षित रखें। मूल पाठ पाने के लिए इसकी आवश्यकता है।"))
        if(tool.id in 101..102) {
            listOf(listOf("7","8","9","/"),listOf("4","5","6","*"),listOf("1","2","3","-"),listOf("0",".","(",")","+")).forEach { keys ->
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                    keys.forEach { k -> FilledTonalButton(
                        onClick={ if(inputs[0].length<128) { inputs[0]+=k;output=null } }, modifier=Modifier.weight(1f),
                        contentPadding=PaddingValues(0.dp)
                    ) { Text(k) } }
                }
            }
        }
        Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            Button(enabled=!busy,onClick={
                val values=inputs.toList()
                busy=true;output=null;error=null;drawing=null
                scope.launch {
                    try {
                        output=withContext(Dispatchers.Default) {
                            checkNotNull(tool.process)(values).also { require(it.length<=524_288) }
                        }
                        if(isCode) drawing=withContext(Dispatchers.Default) {
                            val matrix=generateCode(tool.id,values[0])
                            val pixels=IntArray(matrix.width*matrix.height) { index ->
                                if(matrix[index%matrix.width,index/matrix.width]) android.graphics.Color.BLACK else android.graphics.Color.WHITE
                            }
                            Bitmap.createBitmap(pixels,matrix.width,matrix.height,Bitmap.Config.ARGB_8888)
                        }
                        record()
                    } catch (cancel:kotlinx.coroutines.CancellationException) { throw cancel }
                    catch (failure:Exception) { error=tr("Check that your input matches the requested format and range.","इनपुट का स्वरूप और सीमा जाँचें।") }
                    finally { busy=false }
                }
            }) { Text(tr("Run tool","टूल चलाएँ")) }
            OutlinedButton(enabled=!busy,onClick={ inputs.indices.forEach { inputs[it]="" }; output=null;error=null }) { Text(tr("Reset","रीसेट")) }
        }
        if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        error?.let { Text(it,color=MaterialTheme.colorScheme.error) }
        output?.let { value ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Text(tr("Result","परिणाम"),style=MaterialTheme.typography.titleMedium)
                    drawing?.let { Image(it.asImageBitmap(),tr("Generated code","बनाया गया कोड"),Modifier.fillMaxWidth().heightIn(max=300.dp)) }
                    SelectionContainer { Text(value.ifEmpty { tr("(Empty output)","(खाली परिणाम)") }) }
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick={ save.launch(if(isCode) "toolkit-code.png" else "toolkit-result.txt") }) { Text(tr("Save as","सहेजें")) }
                        if(isCode && drawing!=null) TextButton(onClick={
                            val code=drawing ?: return@TextButton
                            scope.launch {
                                try {
                                    val uri=withContext(Dispatchers.IO) {
                                        writeShare(context,"png") { file -> file.outputStream().use { check(code.compress(Bitmap.CompressFormat.PNG,100,it)) } }
                                    }
                                    shareUri(context,uri,"image/png")
                                } catch (cancel:kotlinx.coroutines.CancellationException) { throw cancel }
                                catch (_:Exception) { error=tr("The code could not be shared.","कोड साझा नहीं किया जा सका।") }
                            }
                        }) { Text(tr("Share image","छवि साझा करें")) }
                        if(!isCode) TextButton(onClick={
                            val intent=Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,value)
                            context.startActivity(Intent.createChooser(intent,tr("Share result","परिणाम साझा करें")))
                        }) { Text(tr("Share","साझा करें")) }
                    }
                }
            }
        }
    }
}
