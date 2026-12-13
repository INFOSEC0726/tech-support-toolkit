package com.techsupport.toolkit

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

private val panel = Color(0xFF102446)
private val blue = Color(0xFF78A7FF)
private val brass = Color(0xFFFFD477)

@Composable internal fun Mark(name: String, modifier: Modifier = Modifier.size(22.dp), color: Color = LocalContentColor.current) {
    Canvas(modifier) {
        val u = size.minDimension / 24
        fun point(x: Int, y: Int) = Offset(x * u, y * u)
        fun line(x: Int, y: Int, x2: Int, y2: Int) = drawLine(color,point(x,y),point(x2,y2),1.7f*u,StrokeCap.Round)
        fun box(x: Int, y: Int, x2: Int, y2: Int) { line(x,y,x2,y); line(x2,y,x2,y2); line(x2,y2,x,y2); line(x,y2,x,y) }
        fun ring(x: Int, y: Int, r: Int) = drawCircle(color,r*u,point(x,y),style=Stroke(1.7f*u))
        when (name) {
            "Home" -> { line(3,11,12,4); line(12,4,21,11); line(5,10,5,21); line(19,10,19,21); line(5,21,19,21); line(10,21,10,15); line(10,15,14,15); line(14,15,14,21) }
            "Explore" -> { ring(12,12,9); line(15,8,13,14); line(13,14,8,16); line(8,16,10,10); line(10,10,15,8) }
            "Saved" -> { line(6,4,18,4); line(6,4,6,21); line(18,4,18,21); line(6,21,12,16); line(12,16,18,21) }
            "History" -> { ring(12,12,8); line(12,7,12,12); line(12,12,16,14); line(3,4,3,10); line(3,10,8,10) }
            "Settings" -> { ring(12,12,7); ring(12,12,3); for (i in 0..7) { val a=i*Math.PI/4; drawLine(color,center+Offset((cos(a)*7*u).toFloat(),(sin(a)*7*u).toFloat()),center+Offset((cos(a)*10*u).toFloat(),(sin(a)*10*u).toFloat()),1.7f*u,StrokeCap.Round) } }
            "Search" -> { ring(10,10,6); line(15,15,20,20) }
            "Theme" -> { ring(12,12,4); line(12,2,12,5); line(12,19,12,22); line(2,12,5,12); line(19,12,22,12); line(5,5,7,7); line(17,17,19,19); line(5,19,7,17); line(17,7,19,5) }
            "Calculator" -> { box(5,3,19,21); line(8,8,16,8); line(8,13,10,13); line(14,13,16,13); line(8,17,10,17); line(14,17,16,17) }
            "Conversion" -> { line(4,8,20,8); line(16,4,20,8); line(16,12,20,8); line(4,16,20,16); line(4,16,8,12); line(4,16,8,20) }
            "Developer" -> { line(8,7,3,12); line(3,12,8,17); line(16,7,21,12); line(21,12,16,17); line(14,5,10,19) }
            "Security" -> { box(5,10,19,20); line(8,10,8,5); line(8,5,16,5); line(16,5,16,10); ring(12,15,1) }
            "PDF" -> { box(5,3,19,21); line(8,8,16,8); line(8,13,16,13); line(8,17,13,17) }
            "Image" -> { box(3,4,21,20); ring(8,9,2); line(4,18,11,12); line(11,12,14,15); line(14,15,17,11); line(17,11,21,16) }
            "Media" -> { box(3,5,21,19); line(10,8,16,12); line(16,12,10,16); line(10,16,10,8) }
            "Files" -> { line(3,6,10,6); line(10,6,12,9); line(12,9,21,9); line(21,9,21,19); line(21,19,3,19); line(3,19,3,6) }
            "Utility" -> { box(4,4,10,10); box(14,4,20,10); box(4,14,10,20); box(14,14,20,20) }
            else -> { line(4,6,20,6); line(4,12,20,12); line(4,18,15,18) }
        }
    }
}

@Composable internal fun ToolkitHero(hindi: Boolean, verified: Int) {
    val reveal = remember { Animatable(0.82f) }
    LaunchedEffect(Unit) { reveal.animateTo(1f, tween(520)) }
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(panel)) {
        Canvas(Modifier.matchParentSize().graphicsLayer { alpha = reveal.value }) {
            val c = Offset(size.width * .94f, size.height * .2f)
            repeat(4) { index -> drawCircle(blue.copy(alpha=.23f-index*.035f),size.height*(.23f+index*.16f),c,style=Stroke(1.dp.toPx())) }
            repeat(12) { index -> drawCircle(brass.copy(alpha=.45f),1.4.dp.toPx(),Offset(size.width*(.72f+(index%4)*.068f),size.height*(.18f+(index/4)*.29f))) }
        }
        Column(Modifier.padding(horizontal=24.dp,vertical=23.dp),verticalArrangement=Arrangement.spacedBy(9.dp)) {
            Text(if(hindi) "डिवाइस पर प्रोसेसिंग" else "ON-DEVICE PROCESSING",color=brass,style=MaterialTheme.typography.labelLarge,fontWeight=FontWeight.SemiBold)
            Text(if(hindi) "आपके रोज़मर्रा के\nडिजिटल टूल" else "Your everyday\ndigital toolkit",color=Color.White,style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.ExtraBold)
            Text(if(hindi) "$verified टूल के इंजन जाँचे गए · ऑफ़लाइन" else "$verified tool engines tested · Offline",color=Color(0xFFD5E4FF),style=MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable internal fun ToolRail(title: String, entries: List<Tool>, hindi: Boolean, open: (Int)->Unit) {
    if(entries.isEmpty()) return
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Text(title,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
        LazyRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            items(entries,key={it.id}) { tool ->
                ElevatedCard(onClick={open(tool.id)},modifier=Modifier.width(158.dp)) {
                    Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(9.dp)) {
                        Mark(tool.category.name,color=MaterialTheme.colorScheme.primary)
                        Text(if(hindi) tool.hi else tool.en,style=MaterialTheme.typography.titleSmall,minLines=2)
                    }
                }
            }
        }
    }
}

@Composable internal fun CategoryRail(hindi: Boolean, count: (Category)->Int, open: (Category)->Unit) {
    Text(if(hindi) "टूल श्रेणियाँ" else "Tool categories",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
    LazyRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        items(Category.entries) { group ->
            val total=count(group)
            FilledTonalButton(onClick={open(group)},enabled=total>0,contentPadding=PaddingValues(horizontal=14.dp,vertical=9.dp)) {
                Mark(group.name,Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text((if(hindi) group.hi else group.en)+" · "+total)
            }
        }
    }
}

@Composable internal fun BrandedEntrance(done: ()->Unit) {
    val reveal=remember { Animatable(0f) }
    val latest by rememberUpdatedState(done)
    LaunchedEffect(Unit) { reveal.animateTo(1f,tween(760)); latest() }
    Box(Modifier.fillMaxSize().background(Color(0xFF08152B)).safeDrawingPadding(),contentAlignment=Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val radius=size.minDimension*.26f
            val progress=reveal.value
            repeat(4) { index ->
                drawCircle(blue.copy(alpha=(.22f-index*.04f)*progress),radius*(.75f+index*.38f),center,style=Stroke(1.dp.toPx()))
            }
            repeat(22) { index ->
                val angle=index*2.39996+progress*.55
                val r=radius*(.8f+(index%7)*.23f)
                val p=center+Offset((cos(angle)*r).toFloat(),(sin(angle)*r).toFloat())
                drawCircle((if(index%3==0) brass else blue).copy(alpha=.5f*progress),((index%3+1)*.7f).dp.toPx(),p)
            }
        }
        Column(Modifier.padding(20.dp).graphicsLayer {
            alpha=reveal.value; scaleX=.93f+.07f*reveal.value;scaleY=scaleX
        },horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(9.dp)) {
            Image(painterResource(R.drawable.brand_mark),"TECH SUPPORT",Modifier.size(124.dp))
            Text("TECH SUPPORT",color=Color.White,style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.ExtraBold)
            Text("TOOLKIT",color=brass,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
            Text("Everything You Need. One Application.",color=Color.White,style=MaterialTheme.typography.bodyMedium)
            Text("Developed by TECH SUPPORT",color=Color(0xFFB8CCEB),style=MaterialTheme.typography.labelLarge)
            Text("Always ready to help you. · ESTD. 2024",color=Color(0xFFB8CCEB),style=MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
internal fun CategoryGrid(hindi: Boolean, count: (Category) -> Int, open: (Category) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = when {
            maxWidth >= 680.dp -> 4
            maxWidth >= 460.dp -> 3
            else -> 2
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(if(hindi) "टूल श्रेणियाँ" else "Tool categories",
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Category.entries.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { category ->
                        val size = count(category)
                        FilledTonalButton(
                            onClick = { open(category) }, enabled = size > 0,
                            modifier = Modifier.weight(1f), shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(12.dp)
                        ) {
                            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Mark(category.name, Modifier.size(20.dp))
                                Text(if(hindi) category.hi else category.en, style = MaterialTheme.typography.labelLarge)
                                Text(if(hindi) "$size टूल" else "$size tools", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}
