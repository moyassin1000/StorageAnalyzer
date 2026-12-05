package com.moyassin.storageanalyzer
import android.Manifest
import android.app.Activity
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*

data class MediaSummary(val files:List<StorageFile>,val trash:List<StorageFile>)
private suspend fun loadDeviceMedia(ctx:Context):MediaSummary=withContext(Dispatchers.IO){
    val all=mutableListOf<StorageFile>();val trash=mutableListOf<StorageFile>()
    val collections=listOf(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,MediaStore.Video.Media.EXTERNAL_CONTENT_URI,MediaStore.Audio.Media.EXTERNAL_CONTENT_URI)
    for(collection in collections){
        ensureActive()
        val projection=arrayOf("_id","_display_name","_size","mime_type","date_modified")
        fun read(trashed:Boolean){
            val cursor=if(Build.VERSION.SDK_INT>=30){
                val args=Bundle().apply{putInt(MediaStore.QUERY_ARG_MATCH_TRASHED,if(trashed)MediaStore.MATCH_ONLY else MediaStore.MATCH_EXCLUDE)}
                ctx.contentResolver.query(collection,projection,args,null)
            }else if(!trashed)ctx.contentResolver.query(collection,projection,null,null,null)else null
            cursor?.use{c->while(c.moveToNext()){
                val f=StorageFile(ContentUris.withAppendedId(collection,c.getLong(0)),c.getString(1)?:"Media","MediaStore",c.getLong(2).coerceAtLeast(0),c.getString(3)?:"",c.getLong(4)*1000)
                if(trashed)trash.add(f) else all.add(f)
            }}
        }
        try{read(false);if(Build.VERSION.SDK_INT>=30)read(true)}catch(_:SecurityException){}
    }
    MediaSummary(all.distinctBy{it.uri}.sortedByDescending{it.bytes},trash.distinctBy{it.uri}.sortedByDescending{it.bytes})
}
@Composable fun MediaOverview(tr:(String,String)->String,onClose:()->Unit){
    val ctx=LocalContext.current
    val ar=tr("en","ar")=="ar"
    fun formatBytes(n:Long)=displayBytes(n,ar)
    var data by remember{mutableStateOf<MediaSummary?>(null)}
    var selected by remember{mutableStateOf(setOf<Uri>())}
    var showTrash by remember{mutableStateOf(false)}
    var revision by remember{mutableStateOf(0)}
    var loading by remember{mutableStateOf(false)}
    var status by remember{mutableStateOf("")}
    var preview by remember{mutableStateOf<StorageFile?>(null)}
    var confirm by remember{mutableStateOf(false)}
    val permissions=remember{
        if(Build.VERSION.SDK_INT>=34)arrayOf(Manifest.permission.READ_MEDIA_IMAGES,Manifest.permission.READ_MEDIA_VIDEO,Manifest.permission.READ_MEDIA_AUDIO,Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
        else if(Build.VERSION.SDK_INT>=33)arrayOf(Manifest.permission.READ_MEDIA_IMAGES,Manifest.permission.READ_MEDIA_VIDEO,Manifest.permission.READ_MEDIA_AUDIO)
        else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }
    val request=rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()){revision++}
    val action=rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()){r->if(r.resultCode==Activity.RESULT_OK){selected=emptySet();revision++}else status=tr("System request cancelled","تم إلغاء طلب النظام")}
    LaunchedEffect(revision){
        loading=true
        try{data=loadDeviceMedia(ctx)}catch(e:CancellationException){throw e}catch(e:Exception){status=localizedError(e,ar)}finally{loading=false}
    }
    val current=if(showTrash)data?.trash.orEmpty()else data?.files.orEmpty()
    val active=current.filter{it.uri in selected}
    if(confirm) AlertDialog(onDismissRequest={confirm=false},title={Text(if(showTrash)tr("Restore selected media?","استعادة الوسائط؟")else tr("Move to Android trash?","نقل إلى سلة Android؟"))},text={Text(tr("Android will ask for confirmation. Selected: ${active.size}. Trashed media may still use space.","سيطلب Android تأكيدًا. المحدد: ${active.size}. قد تبقى المساحة مستخدمة."))},confirmButton={TextButton(onClick={
        confirm=false
        if(Build.VERSION.SDK_INT>=30&&active.isNotEmpty())try{
            val pending=MediaStore.createTrashRequest(ctx.contentResolver,active.map{it.uri},!showTrash)
            action.launch(IntentSenderRequest.Builder(pending.intentSender).build())
        }catch(e:Exception){status=localizedError(e,ar)}
    }){Text(tr("Continue","متابعة"))}},dismissButton={TextButton(onClick={confirm=false}){Text(tr("Cancel","إلغاء"))}})
    AlertDialog(onDismissRequest=onClose,title={Text(tr("Device media overview","تحليل وسائط الجهاز"))},text={
        LazyColumn(Modifier.fillMaxWidth().heightIn(max=480.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            item{Text(tr("Only media visible with Android permissions. Private app files, documents and ungranted media are excluded. No automatic deletion.","الوسائط المسموح بها فقط. لا يشمل ملفات التطبيقات الخاصة أو المستندات أو الوسائط غير المصرح بها. لا حذف تلقائي."))}
            item{OutlinedButton(onClick={request.launch(permissions)}){Text(tr("Grant or change media access","منح أو تغيير صلاحيات الوسائط"))}}
            item{if(loading)LinearProgressIndicator(Modifier.fillMaxWidth());if(status.isNotBlank())Text(status)}
            item{data?.let{d->Text(tr("Visible media: ${d.files.size} • ${formatBytes(d.files.sumOf{it.bytes})}","الوسائط الظاهرة: ${d.files.size} • ${formatBytes(d.files.sumOf{it.bytes})}"));d.files.groupBy{it.kind}.forEach{(k,g)->Text("${translatedCategory(k,ar)}: ${g.size} • ${formatBytes(g.sumOf{it.bytes})}")}}}
            if(Build.VERSION.SDK_INT>=30)item{Row{FilterChip(selected=!showTrash,onClick={showTrash=false;selected=emptySet()},label={Text(tr("Media","الوسائط"))});Spacer(Modifier.width(6.dp));FilterChip(selected=showTrash,onClick={showTrash=true;selected=emptySet()},label={Text(tr("System trash","سلة النظام"))})}}
            if(Build.VERSION.SDK_INT>=30&&active.isNotEmpty())item{Button(onClick={confirm=true}){Text(if(showTrash)tr("Restore ${active.size}","استعادة ${active.size}")else tr("Trash ${active.size}","نقل ${active.size} للسلة"))}}
            items(current,key={it.uri.toString()}){f->Row(Modifier.fillMaxWidth()){if(Build.VERSION.SDK_INT>=30)Checkbox(checked=f.uri in selected,onCheckedChange={v->if(v&&selected.size<100)selected=selected+f.uri else if(!v)selected=selected-f.uri});TextButton(onClick={preview=f},modifier=Modifier.weight(1f)){Text(f.name+" • "+formatBytes(f.bytes))}}}
        }
    },confirmButton={TextButton(onClick=onClose){Text(tr("Close","إغلاق"))}})
    preview?.let{f->FilePreview(f,tr,{preview=null},{try{ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW).setDataAndType(f.uri,f.mime).addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION))}catch(_:Exception){status=tr("No viewer available","لا يوجد عارض متاح")}})}
}
