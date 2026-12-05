package com.moyassin.storageanalyzer

import android.content.Context
import android.net.Uri
import android.media.MediaMetadataRetriever
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.widget.VideoView
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.*
import kotlinx.coroutines.*
import kotlin.coroutines.resume
import java.io.File

@androidx.annotation.OptIn(UnstableApi::class)
suspend fun compressVideo(ctx:Context,source:StorageFile,target:Uri,height:Int,bitrate:Int,progress:(Int)->Unit):Long = withContext(Dispatchers.Main){
    val temp=File.createTempFile("compressed-",".mp4",ctx.cacheDir);temp.delete()
    var transformer:Transformer?=null
    var finished=false
    try{
        coroutineScope{
            val task=async {
                suspendCancellableCoroutine<Unit>{cont->
                    val listener=object:Transformer.Listener{
                        override fun onCompleted(composition:androidx.media3.transformer.Composition,exportResult:ExportResult){if(cont.isActive)cont.resume(Unit)}
                        override fun onError(composition:androidx.media3.transformer.Composition,exportResult:ExportResult,exportException:ExportException){if(cont.isActive)cont.resumeWith(Result.failure(exportException))}
                    }
                    val item=EditedMediaItem.Builder(MediaItem.fromUri(source.uri))
                        .setEffects(Effects(emptyList(),listOf(Presentation.createForHeight(height)))).build()
                    val encoder=DefaultEncoderFactory.Builder(ctx).setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(bitrate).build()).build()
                    val t=Transformer.Builder(ctx).setEncoderFactory(encoder).setVideoMimeType(MimeTypes.VIDEO_H264).addListener(listener).build()
                    transformer=t
                    cont.invokeOnCancellation{android.os.Handler(android.os.Looper.getMainLooper()).post{t.cancel()}}
                    try{t.start(item,temp.absolutePath)}catch(e:Exception){if(cont.isActive)cont.resumeWith(Result.failure(e))}
                }
            }
            while(!task.isCompleted){delay(300);val holder=ProgressHolder();if(transformer?.getProgress(holder)==Transformer.PROGRESS_STATE_AVAILABLE)progress(holder.progress)}
            task.await()
        }
        require(temp.length()>0){"Empty export"}
        val count=withContext(Dispatchers.IO){
            val out=ctx.contentResolver.openOutputStream(target,"w")?:error("Output unavailable")
            temp.inputStream().use{a->out.use{b->a.copyTo(b)}}
        }
        finished=true;progress(100);count
    }finally{
        transformer?.cancel();temp.delete()
        if(!finished)withContext(NonCancellable+Dispatchers.IO){runCatching{android.provider.DocumentsContract.deleteDocument(ctx.contentResolver,target)}}
    }
}

@Composable fun FilePreview(file:StorageFile,tr:(String,String)->String,onClose:()->Unit,onExternal:()->Unit){
    val ctx=LocalContext.current
    var bitmap by remember(file.uri){mutableStateOf<Bitmap?>(null)}
    var info by remember(file.uri){mutableStateOf("")}
    LaunchedEffect(file.uri){
        val data=withContext(Dispatchers.IO){runCatching{
            when(file.kind){
                "Images"->{
                    val opt=BitmapFactory.Options().apply{inJustDecodeBounds=true};ctx.contentResolver.openInputStream(file.uri)?.use{BitmapFactory.decodeStream(it,null,opt)}
                    var sample=1;while(maxOf(opt.outWidth,opt.outHeight)/sample>1200)sample*=2
                    val b=ctx.contentResolver.openInputStream(file.uri)?.use{BitmapFactory.decodeStream(it,null,BitmapFactory.Options().apply{inSampleSize=sample})}
                    val exif=runCatching{ctx.contentResolver.openInputStream(file.uri)?.use{stream->androidx.exifinterface.media.ExifInterface(stream).let{e->listOfNotNull(e.getAttribute(androidx.exifinterface.media.ExifInterface.TAG_DATETIME_ORIGINAL),e.getAttribute(androidx.exifinterface.media.ExifInterface.TAG_MAKE),e.getAttribute(androidx.exifinterface.media.ExifInterface.TAG_MODEL)).joinToString(" • ")}}}.getOrNull().orEmpty()
                    b to ("${opt.outWidth} × ${opt.outHeight}"+if(exif.isNotBlank())" • "+exif else "")
                }
                "Videos"->{val m=MediaMetadataRetriever();try{m.setDataSource(ctx,file.uri);null to "${m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)} × ${m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)} • ${(m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?:0)/1000}s"}finally{m.release()}}
                else->null to file.mime
            }
        }.getOrDefault(null to "")};bitmap=data.first;info=data.second
    }
    AlertDialog(onDismissRequest=onClose,title={Text(file.name)},text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text(displayBytes(file.bytes,tr("en","ar")=="ar"));Text(info);Text(displayDate(file.modified,tr("en","ar")=="ar"));Text(file.path,style=MaterialTheme.typography.bodySmall)
        bitmap?.let{Image(it.asImageBitmap(),contentDescription=file.name,modifier=Modifier.fillMaxWidth().heightIn(max=240.dp))}
        if(file.kind=="Videos")AndroidView(factory={c->VideoView(c).apply{setVideoURI(file.uri);setOnPreparedListener{seekTo(1)};setOnClickListener{if(isPlaying)pause()else start()}}},modifier=Modifier.fillMaxWidth().height(200.dp))
        if(file.kind=="Videos")Text(tr("Tap video to play or pause","اضغط لتشغيل أو إيقاف الفيديو"))
    }},confirmButton={TextButton(onClick=onExternal){Text(tr("Open externally","فتح خارجي"))}},dismissButton={TextButton(onClick=onClose){Text(tr("Close","إغلاق"))}})
}
