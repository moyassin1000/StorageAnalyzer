package com.moyassin.storageanalyzer

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.app.usage.StorageStatsManager
import android.app.usage.UsageStatsManager
import android.os.storage.StorageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.*
import java.io.*
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import org.json.JSONArray
import org.json.JSONObject

data class PhotoInfo(val file:StorageFile,val hash:Long,val width:Int,val height:Int,val brightness:Int,val contrast:Double)
data class PhotoReview(val similar:List<Pair<PhotoInfo,PhotoInfo>>,val lowQuality:List<PhotoInfo>,val analyzed:Int,val skipped:Int)
data class AppInfo(val name:String,val pkg:String,val bytes:Long?,val lastUsed:Long?,val installed:Long,val updated:Long)
data class HistoryEntry(val time:Long,val kind:String,val files:Int,val bytes:Long)
data class TrashEntry(val id:String,val name:String,val mime:String,val bytes:Long,val time:Long)

class AdvancedEngine(private val ctx:Context) {
    private val resolver=ctx.contentResolver
    private val prefs=ctx.getSharedPreferences("advanced",0)
    private val trashDir=File(ctx.filesDir,"review-trash").apply{mkdirs()}
    fun history():List<HistoryEntry> = runCatching {
        val a=JSONArray(prefs.getString("history","[]"))
        (0 until a.length()).map { i->a.getJSONObject(i).let{HistoryEntry(it.getLong("time"),it.getString("kind"),it.getInt("files"),it.getLong("bytes"))} }
    }.getOrDefault(emptyList())
    @Synchronized fun record(kind:String,count:Int,bytes:Long) {
        val a=JSONArray()
        (listOf(HistoryEntry(System.currentTimeMillis(),kind,count,bytes))+history()).take(180).forEach{
            a.put(JSONObject().put("time",it.time).put("kind",it.kind).put("files",it.files).put("bytes",it.bytes))
        }
        prefs.edit().putString("history",a.toString()).apply()
    }
    fun clearHistory(){prefs.edit().remove("history").apply()}
    fun favorites():Set<String> = prefs.getStringSet("favorites",emptySet())?.toSet().orEmpty()
    fun favorite(uri:Uri){val old=favorites();prefs.edit().putStringSet("favorites",if(uri.toString() in old)old-uri.toString() else old+uri.toString()).apply()}
    fun savedRoot():Uri?=prefs.getString("root",null)?.let(Uri::parse)
    fun saveRoot(uri:Uri){prefs.edit().putString("root",uri.toString()).apply()}
    fun folder(uri:Uri)=DocumentFile.fromTreeUri(ctx,uri)?.takeIf{it.isDirectory&&it.canWrite()}?:error("Destination is unavailable or read-only")
    private fun safeName(s:String):String {
        require(s.isNotBlank() && s!="." && s!=".." && !s.contains('/') && !s.contains('\\') && !s.contains('\u0000')){"Invalid file name"}
        return s
    }
    private fun create(dir:DocumentFile,mime:String,name:String):DocumentFile {
        safeName(name)
        require(dir.findFile(name)==null){"Destination already contains $name"}
        return dir.createFile(mime.ifBlank{"application/octet-stream"},name)?:error("Cannot create $name")
    }
    private fun input(uri:Uri)=resolver.openInputStream(uri)?:error("Cannot read file")
    private fun output(uri:Uri)=resolver.openOutputStream(uri,"w")?:error("Cannot write file")
    private suspend fun transfer(from:InputStream,to:OutputStream,digest:MessageDigest?=null,limit:Long=Long.MAX_VALUE):Long{
        val buffer=ByteArray(128*1024);var total=0L
        while(true){currentCoroutineContext().ensureActive();val n=from.read(buffer);if(n<0)break;total+=n;require(total<=limit){"Extraction limit exceeded"};to.write(buffer,0,n);digest?.update(buffer,0,n)}
        return total
    }
    private suspend fun hash(uri:Uri):ByteArray{val d=MessageDigest.getInstance("SHA-256");input(uri).use{transfer(it,object:OutputStream(){override fun write(b:Int){};override fun write(b:ByteArray,off:Int,len:Int){}},d)};return d.digest()}
    suspend fun copy(files:List<StorageFile>,dest:Uri,move:Boolean):Int=withContext(Dispatchers.IO){
        val dir=folder(dest);var count=0
        for(f in files){
            ensureActive()
            val new=create(dir,f.mime,f.name)
            try{
                val digest=MessageDigest.getInstance("SHA-256")
                val n=input(f.uri).use{a->output(new.uri).use{b->transfer(a,b,digest)}}
                require(n==f.bytes && hash(new.uri).contentEquals(digest.digest())){"Copy verification failed"}
            }catch(e:Throwable){runCatching{new.delete()};throw e}
            if(move){
                // Only remove a source after a verified copy, and recheck against the current source.
                require(hash(f.uri).contentEquals(hash(new.uri))){"Source changed; verified copy retained"}
                require(DocumentsContract.deleteDocument(resolver,f.uri)){"Copy saved, source retained"}
            }
            count++
        };record(if(move)"Move" else "Copy",count,files.sumOf{it.bytes});count
    }
    suspend fun rename(f:StorageFile,name:String)=withContext(Dispatchers.IO){
        safeName(name);require(name!=f.name){"Name unchanged"}
        DocumentsContract.renameDocument(resolver,f.uri,name)?:error("Provider does not support rename")
    }
    suspend fun mkdir(root:Uri,name:String)=withContext(Dispatchers.IO){val d=folder(root);safeName(name);require(d.findFile(name)==null){"Name already exists"};d.createDirectory(name)?:error("Cannot create folder")}
    suspend fun zip(files:List<StorageFile>,dest:Uri):Int=withContext(Dispatchers.IO){
        val doc=create(folder(dest),"application/zip","StorageAnalyzer-${System.currentTimeMillis()}.zip")
        try{ZipOutputStream(BufferedOutputStream(output(doc.uri))).use{z->files.forEachIndexed{i,f->ensureActive();z.putNextEntry(ZipEntry("${i+1}_${safeName(f.name)}"));input(f.uri).use{transfer(it,z)};z.closeEntry()}}}catch(e:Throwable){runCatching{doc.delete()};throw e}
        files.size
    }
    suspend fun unzip(f:StorageFile,dest:Uri):Int=withContext(Dispatchers.IO){
        require(f.name.endsWith(".zip",true)){"Only ZIP extraction is supported"}
        val dir=folder(dest);val unpack=dir.createDirectory("Extracted-${System.currentTimeMillis()}")?:error("Cannot create destination")
        var total=0L;var count=0
        try{ZipInputStream(BufferedInputStream(input(f.uri))).use{z->
            while(true){ensureActive();val e=z.nextEntry?:break
                require(++count<=5000){"Too many archive entries"}
                val parts=e.name.trimEnd('/').split('/')
                require(parts.isNotEmpty()&&parts.size<=25){"Invalid archive path"};parts.forEach{safeName(it)}
                var parent=unpack
                for(p in parts.dropLast(if(e.isDirectory)0 else 1)){parent=parent.findFile(p)?.takeIf{it.isDirectory}?:parent.createDirectory(p)?:error("Cannot create archive folder")}
                if(!e.isDirectory){val out=create(parent,"application/octet-stream",parts.last());total+=output(out.uri).use{transfer(z,it,limit=2L*1024*1024*1024-total)}}
                z.closeEntry()
            }
        }}catch(e:Throwable){runCatching{unpack.delete()};throw e}
        count
    }
    private fun bitmap(uri:Uri,max:Int):Bitmap?{
        val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true}
        input(uri).use{BitmapFactory.decodeStream(it,null,bounds)}
        if(bounds.outWidth<=0||bounds.outHeight<=0)return null
        var sample=1;while(maxOf(bounds.outWidth,bounds.outHeight)/sample>max)sample*=2
        return input(uri).use{BitmapFactory.decodeStream(it,null,BitmapFactory.Options().apply{inSampleSize=sample})}
    }
    suspend fun reviewPhotos(files:List<StorageFile>,progress:(Int)->Unit):PhotoReview=withContext(Dispatchers.IO){
        val photos=files.filter{it.kind=="Images"};val infos=mutableListOf<PhotoInfo>();var skipped=0
        for((i,f) in photos.withIndex()){
            ensureActive()
            try{
                val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true};input(f.uri).use{BitmapFactory.decodeStream(it,null,bounds)}
                val original=bitmap(f.uri,128)?:error("Unsupported image")
                val b=Bitmap.createScaledBitmap(original,9,8,true);val pixels=IntArray(72);b.getPixels(pixels,0,9,0,0,9,8)
                val gray=pixels.map{(Color.red(it)*299+Color.green(it)*587+Color.blue(it)*114)/1000}
                var hash=0L;var edge=0.0
                for(y in 0..7)for(x in 0..7){val d=gray[y*9+x]-gray[y*9+x+1];if(d>0)hash=hash or (1L shl (y*8+x));edge+=kotlin.math.abs(d)}
                infos.add(PhotoInfo(f,hash,bounds.outWidth,bounds.outHeight,gray.average().toInt(),edge/64))
                if(b!==original)b.recycle();original.recycle()
            }catch(e:CancellationException){throw e}catch(_:Exception){skipped++}
            progress(i+1)
        }
        val pairs=mutableListOf<Pair<PhotoInfo,PhotoInfo>>()
        // Bounded comparison: candidate buckets on four 16-bit bands; never label similar photos exact duplicates.
        val index=HashMap<Int,MutableList<PhotoInfo>>()
        for(p in infos){ensureActive();val candidates=LinkedHashSet<PhotoInfo>()
            for(b in 0..3){val key=(b shl 16) or ((p.hash ushr (b*16)).toInt() and 65535);val bucket=index.getOrPut(key){mutableListOf()};candidates.addAll(bucket.takeLast(150));bucket.add(p)}
            for(q in candidates){if(java.lang.Long.bitCount(p.hash xor q.hash)<=6 && pairs.size<500)pairs.add(q to p)}
        }
        PhotoReview(pairs,infos.filter{it.width<640||it.height<480||it.brightness<35||it.contrast<3},infos.size,skipped)
    }
    suspend fun compressImages(files:List<StorageFile>,dest:Uri,quality:Int,maxDimension:Int,format:String,progress:(Int)->Unit):Triple<Int,Long,Long> = withContext(Dispatchers.IO){
        val dir=folder(dest);var count=0;var original=0L;var exported=0L
        for(f in files.filter{it.kind=="Images"}){
            ensureActive();val b=bitmap(f.uri,maxDimension)?:continue
            val scale=minOf(1f,maxDimension.toFloat()/maxOf(b.width,b.height))
            val scaled=if(scale<1)Bitmap.createScaledBitmap(b,(b.width*scale).toInt().coerceAtLeast(1),(b.height*scale).toInt().coerceAtLeast(1),true)else b
            val kind=when(format){"PNG"->Bitmap.CompressFormat.PNG;"WEBP"->Bitmap.CompressFormat.WEBP;else->Bitmap.CompressFormat.JPEG}
            val ext=when(format){"PNG"->"png";"WEBP"->"webp";else->"jpg"}
            val doc=create(dir,if(ext=="jpg")"image/jpeg" else "image/$ext","${f.name.substringBeforeLast('.')}-${System.currentTimeMillis()}.$ext")
            try{require(output(doc.uri).use{scaled.compress(kind,quality,it)}){"Compression failed"}}catch(e:Throwable){runCatching{doc.delete()};throw e}finally{if(scaled!==b)scaled.recycle();b.recycle()}
            original+=f.bytes;exported+=doc.length();progress(++count)
        };record("Image export",count,0);Triple(count,original,exported)
    }
    fun trash():List<TrashEntry> = trashDir.listFiles()?.filter{it.name.endsWith(".json")}?.mapNotNull{f->runCatching{val j=JSONObject(f.readText());TrashEntry(j.getString("id"),j.getString("name"),j.getString("mime"),j.getLong("bytes"),j.getLong("time"))}.getOrNull()}.orEmpty()
    suspend fun trashFiles(files:List<StorageFile>):Int=withContext(Dispatchers.IO){
        var count=0
        for(f in files){ensureActive();val id=UUID.randomUUID().toString();val data=File(trashDir,"$id.bin");val meta=File(trashDir,"$id.json")
            require(trashDir.usableSpace>f.bytes+1024*1024){"Not enough space for recoverable copy"}
            val digest=MessageDigest.getInstance("SHA-256")
            try{
                val n=input(f.uri).use{a->data.outputStream().use{b->transfer(a,b,digest)}}
                val expected=digest.digest()
                val check=MessageDigest.getInstance("SHA-256")
                data.inputStream().use{transfer(it,object:OutputStream(){override fun write(b:Int){};override fun write(b:ByteArray,off:Int,len:Int){}},check)}
                require(n==f.bytes&&check.digest().contentEquals(expected)&&hash(f.uri).contentEquals(expected)){"Backup verification failed"}
                meta.writeText(JSONObject().put("id",id).put("name",f.name).put("mime",f.mime).put("bytes",n).put("time",System.currentTimeMillis()).toString())
            }catch(e:Throwable){meta.delete();data.delete();throw e}
            // If provider refuses deletion, keep the recoverable backup and leave the original untouched.
            require(DocumentsContract.deleteDocument(resolver,f.uri)){"Backup retained; provider refused deletion"}
            count++
        };record("Moved to private trash",count,0);count
    }
    suspend fun restore(entry:TrashEntry,dest:Uri)=withContext(Dispatchers.IO){
        val data=File(trashDir,"${entry.id}.bin");require(data.isFile&&data.length()==entry.bytes){"Backup unavailable"}
        val out=create(folder(dest),entry.mime,entry.name)
        try{val d=MessageDigest.getInstance("SHA-256");data.inputStream().use{a->output(out.uri).use{b->transfer(a,b,d)}};require(hash(out.uri).contentEquals(d.digest())){"Restore verification failed"}}
        catch(e:Throwable){runCatching{out.delete()};throw e}
        purge(entry)
    }
    fun purge(entry:TrashEntry){require(File(trashDir,"${entry.id}.bin").delete()){"Could not remove backup"};File(trashDir,"${entry.id}.json").delete()}
    suspend fun apps():List<AppInfo> = withContext(Dispatchers.IO){
        val pm=ctx.packageManager;val usage=ctx.getSystemService(UsageStatsManager::class.java);val stats=ctx.getSystemService(StorageStatsManager::class.java)
        val now=System.currentTimeMillis();val last=runCatching{usage.queryAndAggregateUsageStats(now-30L*86400000,now)}.getOrDefault(emptyMap())
        pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0).distinctBy{it.activityInfo.packageName}.mapNotNull{r->
            runCatching{
                val pkg=r.activityInfo.packageName;val info=pm.getPackageInfo(pkg,0)
                val bytes=runCatching{val s=stats.queryStatsForPackage(StorageManager.UUID_DEFAULT,pkg,android.os.Process.myUserHandle());s.appBytes+s.dataBytes}.getOrNull()
                AppInfo(r.loadLabel(pm).toString(),pkg,bytes,last[pkg]?.lastTimeUsed,info.firstInstallTime,info.lastUpdateTime)
            }.getOrNull()
        }.sortedByDescending{it.bytes?:-1}
    }
    suspend fun report(dest:Uri,files:List<StorageFile>,pdf:Boolean,ar:Boolean=false)=withContext(Dispatchers.IO){
        val summaries=files.groupBy{it.kind}.map{(k,v)->Triple(translatedCategory(k,ar),v.size,v.sumOf{it.bytes})}
        fun tr(e:String,a:String)=if(ar)a else e
        if(!pdf)output(dest).bufferedWriter(Charsets.UTF_8).use{w->
            if(ar)w.write("\uFEFF")
            w.appendLine(tr("Category,Files,Bytes","الفئة,عدد الملفات,الحجم بالبايت"))
            summaries.forEach{w.appendLine("${it.first},${it.second},${it.third}")}
            w.appendLine(tr("History date,Action,Files,Bytes","تاريخ النشاط,العملية,عدد الملفات,الحجم بالبايت"))
            history().forEach{w.appendLine("${it.time},${translatedAction(it.kind,ar)},${it.files},${it.bytes}")}
        }else {val doc=PdfDocument();try{
            val lines=listOf(tr("Storage Analyzer - local scan report","محلل مساحة التخزين - تقرير الفحص المحلي"),tr("Generated: ","تاريخ التقرير: ")+displayDate(System.currentTimeMillis(),ar),tr("Scanned files: ${files.size}","عدد الملفات المفحوصة: ${files.size}"),tr("Scanned size: ","الحجم المفحوص: ")+displayBytes(files.sumOf{it.bytes},ar))+summaries.map{"${it.first}: ${it.second} "+tr("files","ملف")+" - "+displayBytes(it.third,ar)}+listOf(tr("Recent activity","النشاط الأخير"))+history().take(30).map{displayDate(it.time,ar)+"  "+translatedAction(it.kind,ar)+": ${it.files}"}
            lines.chunked(23).forEachIndexed{i,chunk->
                val page=doc.startPage(PdfDocument.PageInfo.Builder(595,842,i+1).create())
                val paint=android.text.TextPaint(Paint.ANTI_ALIAS_FLAG).apply{textSize=14f;color=android.graphics.Color.BLACK}
                var y=36f
                chunk.forEach{line->
                    val layout=android.text.StaticLayout.Builder.obtain(line,0,line.length,paint,523).setAlignment(android.text.Layout.Alignment.ALIGN_NORMAL).setTextDirection(if(ar)android.text.TextDirectionHeuristics.RTL else android.text.TextDirectionHeuristics.LTR).build()
                    page.canvas.save();page.canvas.translate(36f,y);layout.draw(page.canvas);page.canvas.restore();y+=layout.height+10
                }
                doc.finishPage(page)
            }
            output(dest).use{doc.writeTo(it)}
        }finally{doc.close()}}
    }
}
