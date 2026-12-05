package com.moyassin.storageanalyzer
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*

private val chartColors=listOf(Color(0xFF2563EB),Color(0xFF8B5CF6),Color(0xFF22D3EE),Color(0xFF10B981),Color(0xFFF59E0B),Color(0xFFEF4444),Color(0xFF64748B))
@Composable fun CategoryRing(files:List<StorageFile>,tr:(String,String)->String){
    val groups=remember(files){files.groupBy{it.kind}.mapValues{it.value.sumOf{f->f.bytes}}.entries.sortedByDescending{it.value}}
    val total=groups.sumOf{it.value};if(total<=0)return
    Card(Modifier.fillMaxWidth()){Column(Modifier.padding(16.dp),horizontalAlignment=Alignment.CenterHorizontally){
        Text(tr("Storage distribution","توزيع الملفات"),style=MaterialTheme.typography.titleMedium)
        Canvas(Modifier.size(150.dp).padding(15.dp)){var start=-90f;groups.forEachIndexed{i,g->val angle=g.value.toFloat()/total*360f;drawArc(chartColors[i%chartColors.size],start,angle,false,style=Stroke(width=18.dp.toPx()));start+=angle}}
        groups.forEachIndexed{i,g->Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Canvas(Modifier.size(12.dp)){drawCircle(chartColors[i%chartColors.size])};Spacer(Modifier.width(8.dp));Text(translatedCategory(g.key,tr("en","ar")=="ar"),Modifier.weight(1f));Text(displayBytes(g.value,tr("en","ar")=="ar"))}}
    }}
}
@Composable fun FolderMap(groups:Map<String,List<StorageFile>>,tr:(String,String)->String,onSelect:(List<StorageFile>)->Unit){
    val top=groups.entries.sortedByDescending{it.value.sumOf{f->f.bytes}}.take(8).filter{it.value.sumOf{f->f.bytes}>0}
    if(top.isEmpty())return
    Text(tr("Folder size map (top 8)","خريطة أحجام المجلدات (أكبر 8)"))
    val total=top.sumOf{it.value.sumOf{f->f.bytes}}
    // Slice-and-dice treemap: each rectangle's area is exactly proportional to its bytes.
    BoxWithConstraints(Modifier.fillMaxWidth().height(240.dp)){
        val w=maxWidth;val h=maxHeight
        val entries=top.map{it to it.value.sumOf{f->f.bytes}}
        var x=0f
        entries.chunked(2).forEachIndexed{row,pair->
            val sum=pair.sumOf{it.second};val fraction=sum.toFloat()/total
            var y=0f
            pair.forEachIndexed{i,(g,bytes)->
                val frac=bytes.toFloat()/sum
                Surface(color=chartColors[(row*2+i)%chartColors.size],modifier=Modifier.offset(x=w*x,y=h*y).width(w*fraction).height(h*frac).clickable{onSelect(g.value)}){
                    if(fraction>.10f&&frac>.12f)Column(Modifier.padding(5.dp)){Text(g.key.substringAfterLast('/'),color=Color.White,maxLines=1,style=MaterialTheme.typography.labelSmall);Text(displayBytes(bytes,tr("en","ar")=="ar"),color=Color.White,maxLines=1,style=MaterialTheme.typography.labelSmall)}
                }
                y+=frac
            }
            x+=fraction
        }
    }
}
private suspend fun thumbnail(ctx:Context,f:StorageFile):Bitmap?=withContext(Dispatchers.IO){runCatching{
    if(f.kind!="Images")return@runCatching null
    val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true};ctx.contentResolver.openInputStream(f.uri)?.use{BitmapFactory.decodeStream(it,null,bounds)}
    var n=1;while(maxOf(bounds.outWidth,bounds.outHeight)/n>500)n*=2
    ctx.contentResolver.openInputStream(f.uri)?.use{BitmapFactory.decodeStream(it,null,BitmapFactory.Options().apply{inSampleSize=n})}
}.getOrNull()}
@Composable fun GalleryTile(f:StorageFile,arabic:Boolean,selected:Boolean,check:()->Unit,open:()->Unit){
    val ctx=LocalContext.current;val b by produceState<Bitmap?>(null,f.uri){value=thumbnail(ctx,f)}
    Card(Modifier.fillMaxWidth()){Column(Modifier.padding(8.dp)){
        Box(Modifier.fillMaxWidth().height(110.dp).clickable(onClick=open),contentAlignment=Alignment.Center){if(b!=null)Image(b!!.asImageBitmap(),f.name,Modifier.fillMaxSize(),contentScale=ContentScale.Fit)else Icon(Icons.Default.InsertDriveFile,translatedCategory(f.kind,arabic),modifier=Modifier.size(42.dp))}
        Text(f.name,maxLines=1);Row(verticalAlignment=Alignment.CenterVertically){Checkbox(checked=selected,onCheckedChange={check()});Text(displayBytes(f.bytes,arabic))}
    }}
}
@Composable fun ComparePhotos(a:StorageFile,b:StorageFile,tr:(String,String)->String,close:()->Unit){
    val ctx=LocalContext.current;val x by produceState<Bitmap?>(null,a.uri){value=thumbnail(ctx,a)};val y by produceState<Bitmap?>(null,b.uri){value=thumbnail(ctx,b)}
    AlertDialog(onDismissRequest=close,title={Text(tr("Compare photos","مقارنة الصور"))},text={Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){listOf(a to x,b to y).forEach{(f,img)->Column(Modifier.weight(1f)){img?.let{Image(it.asImageBitmap(),f.name,Modifier.fillMaxWidth().height(160.dp),contentScale=ContentScale.Fit)};Text(f.name,maxLines=2);Text(displayBytes(f.bytes,tr("en","ar")=="ar"))}}}},confirmButton={TextButton(onClick=close){Text(tr("Close","إغلاق"))}})
}
