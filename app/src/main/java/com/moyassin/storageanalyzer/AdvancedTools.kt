package com.moyassin.storageanalyzer

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import androidx.documentfile.provider.DocumentFile

@Composable
fun AdvancedTools(files:List<StorageFile>,selected:List<StorageFile>,root:Uri?,tr:(String,String)->String,onChanged:()->Unit,onPreview:(StorageFile)->Unit,onSelect:(Set<Uri>)->Unit,mode:String,onMode:(String)->Unit,onBusy:(Boolean)->Unit,allCopiesSelected:Boolean,onPickFiles:()->Unit){
    val ctx=LocalContext.current;val ar=tr("en","ar")=="ar";val engine=remember{AdvancedEngine(ctx)};val scope=rememberCoroutineScope()
    fun formatBytes(n:Long)=displayBytes(n,ar)
    var job by remember{mutableStateOf<Job?>(null)}
    var busy by remember{mutableStateOf(false)}
    LaunchedEffect(busy){onBusy(busy)}
    DisposableEffect(Unit){onDispose{onBusy(false)}}
    var status by remember{mutableStateOf("")}
    var quality by remember{mutableStateOf(80f)}
    var bitrate by remember{mutableStateOf("2500")}
    var dimension by remember{mutableStateOf("1280")}
    var format by remember{mutableStateOf("JPEG")}
    var name by remember{mutableStateOf("")}
    var photoReview by remember{mutableStateOf<PhotoReview?>(null)}
    var apps by remember{mutableStateOf<List<AppInfo>>(emptyList())}
    var trash by remember{mutableStateOf(engine.trash())}
    var history by remember{mutableStateOf(engine.history())}
    var favorites by remember{mutableStateOf(engine.favorites())}
    var pendingDest by remember{mutableStateOf<((Uri)->Unit)?>(null)}
    var confirmAction by remember{mutableStateOf<(() -> Unit)?>(null)}
    var confirmText by remember{mutableStateOf("")}
    var compare by remember{mutableStateOf<Pair<StorageFile,StorageFile>?>(null)}
    compare?.let{p->ComparePhotos(p.first,p.second,tr){compare=null}}
    fun refresh(){trash=engine.trash();history=engine.history();favorites=engine.favorites()}
    fun runTask(action:suspend ()->String){
        if(busy)return
        busy=true;status=tr("Working…","جاري التنفيذ…")
        job=scope.launch{
            try{status=action()}catch(e:CancellationException){status=tr("Cancelled. Completed operations are retained.","تم الإلغاء. العمليات المكتملة محفوظة.");throw e}
            catch(e:Exception){status=tr("Operation stopped: ","توقفت العملية: ")+localizedError(e,ar)}
            finally{busy=false;refresh()}
        }
    }
    fun confirm(text:String,action:()->Unit){confirmText=text;confirmAction=action}
    val destination=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()){uri->
        val action=pendingDest;pendingDest=null;if(uri!=null)action?.invoke(uri)
    }
    fun choose(action:(Uri)->Unit){pendingDest=action;destination.launch(null)}
    val csv=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")){u->if(u!=null)runTask{engine.report(u,files,false,ar);tr("CSV saved","تم حفظ CSV")}}
    val pdf=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")){u->if(u!=null)runTask{engine.report(u,files,true,ar);tr("PDF saved","تم حفظ PDF")}}
    if(confirmAction!=null) AlertDialog(onDismissRequest={confirmAction=null},title={Text(tr("Confirm action","تأكيد العملية"))},text={Text(confirmText)},confirmButton={TextButton(onClick={val a=confirmAction;confirmAction=null;a?.invoke()}){Text(tr("Confirm","تأكيد"))}},dismissButton={TextButton(onClick={confirmAction=null}){Text(tr("Cancel","إلغاء"))}})
    Column(verticalArrangement=Arrangement.spacedBy(10.dp)){
        SectionHeading(tr("Advanced tools","الأدوات المتقدمة"),tr("Choose a tool from the menu.","اختر الأداة المناسبة من القائمة."))
        Text(tr("Selected files: ${selected.size}","الملفات المحددة: ${selected.size}")+" • "+formatBytes(selected.sumOf{it.bytes}))
        if(!busy){ToolMenu(mode,tr,onMode);if(mode in listOf("Files","Media","Trash"))OutlinedButton(onClick=onPickFiles,modifier=Modifier.fillMaxWidth()){Text(if(selected.isEmpty())tr("Choose files first","اختر الملفات أولًا")else tr("Change selected files","تغيير الملفات المحددة"))}} else Text(tr("Operation in progress","عملية قيد التنفيذ"))
        if(status.isNotBlank())Text(status,style=MaterialTheme.typography.bodyMedium)
        if(busy){LinearProgressIndicator(Modifier.fillMaxWidth());TextButton(onClick={job?.cancel()}){Text(tr("Cancel task","إلغاء العملية"))}}
        when(mode){
            "Review"->{
                Text(tr("Similar photos are suggestions, not verified duplicates.","الصور المتشابهة اقتراحات وليست نسخًا مطابقة مؤكدة."))
                Button(enabled=!busy&&files.any{it.kind=="Images"},onClick={runTask{photoReview=engine.reviewPhotos(files){n->status=tr("Reviewed $n images","تمت مراجعة $n صورة")};val r=photoReview!!;tr("Reviewed ${r.analyzed}; skipped ${r.skipped}","تمت مراجعة ${r.analyzed}؛ تعذر ${r.skipped}")}}){Text(tr("Analyze similar and low-quality photos","تحليل الصور المتشابهة والمنخفضة الجودة"))}
                photoReview?.let{r->
                    Text(tr("Similar pairs: ${r.similar.size} (up to 500)","الأزواج المتشابهة: ${r.similar.size} (حتى 500)"))
                    r.similar.take(30).forEach{(a,b)->Card{Column(Modifier.padding(10.dp)){Text(a.file.name+" / "+b.file.name);Row{TextButton(onClick={compare=a.file to b.file}){Text(tr("Compare","مقارنة"))};TextButton(onClick={onPreview(a.file)}){Text("1")};TextButton(onClick={onPreview(b.file)}){Text("2")};TextButton(onClick={onSelect(setOf(b.file.uri))}){Text(tr("Select second","تحديد الثانية"))}}}}}
                    Text(tr("Quality suggestions: ${r.lowQuality.size}","اقتراحات الجودة: ${r.lowQuality.size}"))
                    r.lowQuality.take(30).forEach{p->TextButton(onClick={onPreview(p.file)}){Text("${p.file.name} • ${p.width} × ${p.height}")}}
                }
                val groups=cleanupSuggestions(files,System.currentTimeMillis())
                val candidates=groups.flatMap{it.files}.distinctBy{it.uri}
                groups.forEach{g->Card(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp)){Text(if(ar)g.arabic else g.english,fontWeight=FontWeight.Bold);Text("${g.files.size} • ${formatBytes(g.files.sumOf{it.bytes})}");TextButton(enabled=g.files.isNotEmpty()&&!busy,onClick={onSelect(g.files.map{it.uri}.toSet())}){Text(tr("Review this category","مراجعة هذه الفئة"))}}}}
                Text(tr("Potential cleanup: ${candidates.size} • ${formatBytes(candidates.sumOf{it.bytes})}","تنظيف مقترح: ${candidates.size} • ${formatBytes(candidates.sumOf{it.bytes})}"))
                Text(tr("Review carefully. Old downloads and installers may still be important.","راجع بعناية؛ التنزيلات القديمة قد تكون مهمة."))
                OutlinedButton(enabled=candidates.isNotEmpty(),onClick={onSelect(candidates.map{it.uri}.toSet())}){Text(tr("Review suggested files","مراجعة الملفات المقترحة"))}
            }
            "Folders"->{
                val groups=files.groupBy{it.path.substringBeforeLast('/')}
                val total=files.sumOf{it.bytes}
                FolderMap(groups,tr){onSelect(it.map{f->f.uri}.toSet())}
                groups.entries.sortedByDescending{it.value.sumOf{f->f.bytes}}.take(100).forEach{(p,g)->Card(Modifier.fillMaxWidth()){Column(Modifier.padding(10.dp)){
                    Text(p,fontWeight=FontWeight.Bold);Text("${g.size} • ${formatBytes(g.sumOf{it.bytes})}")
                    LinearProgressIndicator(progress={if(total>0)g.sumOf{it.bytes}.toFloat()/total else 0f},modifier=Modifier.fillMaxWidth())
                    TextButton(onClick={onSelect(g.map{it.uri}.toSet())}){Text(tr("Select folder files","تحديد ملفات المجلد"))}
                }}}
                listOf("WhatsApp","Telegram","Screenshots","Download").forEach{k->val g=files.filter{it.path.contains(k,true)};Text("${translatedCategory(k,ar)}: ${g.size} • ${formatBytes(g.sumOf{it.bytes})}");TextButton(enabled=g.isNotEmpty(),onClick={onSelect(g.map{it.uri}.toSet())}){Text(tr("Review ","مراجعة ")+translatedCategory(k,ar))}}
            }
            "Files"->{
                OutlinedTextField(value=name,onValueChange={name=it},label={Text(tr("New file/folder name","الاسم الجديد للملف أو المجلد"))},singleLine=true,modifier=Modifier.fillMaxWidth())
                Button(enabled=!busy&&root!=null&&name.isNotBlank(),onClick={runTask{engine.mkdir(root!!,name);onChanged();tr("Folder created","تم إنشاء المجلد")}}){Text(tr("Create folder in selected root","إنشاء مجلد داخل المجلد المختار"))}
                OutlinedButton(enabled=!busy&&selected.size==1&&name.isNotBlank(),onClick={runTask{engine.rename(selected.first(),name);onChanged();tr("Renamed","تمت إعادة التسمية")}}){Text(tr("Rename selected file","إعادة تسمية الملف المحدد"))}
                OutlinedButton(enabled=!busy&&selected.isNotEmpty(),onClick={choose{u->runTask{val n=engine.copy(selected,u,false);onChanged();tr("Copied $n","تم نسخ $n")}}}){Text(tr("Copy to folder","نسخ إلى مجلد"))}
                OutlinedButton(enabled=!busy&&selected.isNotEmpty(),onClick={confirm(tr("Move selected files? Sources are removed only after verified copies.","نقل الملفات؟ لن تُحذف المصادر إلا بعد التحقق من النسخ.")){choose{u->runTask{val n=engine.copy(selected,u,true);onChanged();tr("Moved $n","تم نقل $n")}}}}){Text(tr("Move to folder","نقل إلى مجلد"))}
                OutlinedButton(enabled=!busy&&selected.isNotEmpty(),onClick={choose{u->runTask{val n=engine.zip(selected,u);onChanged();tr("Archived $n files","تم ضغط $n ملف")}}}){Text(tr("Create ZIP","إنشاء ZIP"))}
                OutlinedButton(enabled=!busy&&selected.size==1&&selected.first().name.endsWith(".zip",true),onClick={choose{u->runTask{val n=engine.unzip(selected.first(),u);onChanged();tr("Extracted $n entries","تم فك $n عنصر")}}}){Text(tr("Extract ZIP safely","فك ضغط ZIP بأمان"))}
                OutlinedButton(enabled=selected.isNotEmpty(),onClick={try{val intent=Intent(Intent.ACTION_SEND_MULTIPLE).setType("*/*").putParcelableArrayListExtra(Intent.EXTRA_STREAM,ArrayList(selected.map{it.uri})).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);ctx.startActivity(Intent.createChooser(intent,tr("Share files","مشاركة الملفات")))}catch(e:Exception){status=localizedError(e,ar)}}){Text(tr("Share selected","مشاركة المحدد"))}
                TextButton(enabled=selected.size==1,onClick={engine.favorite(selected.first().uri);refresh()}){Text(tr("Toggle favorite","إضافة أو إزالة المفضلة"))}
                Text(tr("Favorites in current scan","المفضلة في الفحص الحالي"))
                files.filter{it.uri.toString() in favorites}.take(50).forEach{f->TextButton(onClick={onPreview(f)}){Text(f.name)}}
            }
            "Media"->{
                Text(tr("Select files first. Originals are preserved. Choose an output folder.","حدد الملفات أولًا. يتم الاحتفاظ بالأصول. اختر مجلد الإخراج."))
                Text(tr("Image quality ${quality.toInt()}%","جودة الصور ${quality.toInt()}%"));Slider(value=quality,onValueChange={quality=it},valueRange=20f..100f)
                Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){listOf("JPEG","PNG","WEBP").forEach{f->FilterChip(selected=format==f,onClick={format=f},label={Text(f)})}}
                OutlinedTextField(value=dimension,onValueChange={dimension=normalizeDigits(it).filter(Char::isDigit).take(4)},label={Text(tr("Max image dimension / video height","أقصى بُعد للصورة / ارتفاع الفيديو"))},singleLine=true)
                val size=dimension.toIntOrNull()?.coerceIn(240,3840)?:1280
                OutlinedTextField(value=bitrate,onValueChange={bitrate=normalizeDigits(it).filter(Char::isDigit).take(5)},label={Text(tr("Video bitrate (kbps)","معدل بت الفيديو (كيلوبت/ثانية)"))},singleLine=true)
                val bps=(bitrate.toIntOrNull()?:2500).coerceIn(250,50000)*1000
                Button(enabled=!busy&&selected.any{it.kind=="Images"},onClick={choose{u->runTask{val n=engine.compressImages(selected,u,quality.toInt(),size,format){i->status=tr("Images: $i","الصور: $i")};onChanged();tr("Saved ${n.first} images: ${formatBytes(n.second)} → ${formatBytes(n.third)}","تم حفظ ${n.first} صورة: ${formatBytes(n.second)} ← ${formatBytes(n.third)}")}}}){Text(tr("Compress images","ضغط الصور"))}
                Button(enabled=!busy&&selected.any{it.kind=="Videos"},onClick={choose{u->runTask{
                    var saved=0L;var original=0L;val videos=selected.filter{it.kind=="Videos"}
                    for((i,f) in videos.withIndex()){
                        val dir=withContext(Dispatchers.IO){engine.folder(u)}
                        val out=withContext(Dispatchers.IO){dir.createFile("video/mp4","${f.name.substringBeforeLast('.')}-${System.currentTimeMillis()}.mp4")?:error("Cannot create file")}
                        saved+=compressVideo(ctx,f,out.uri,size.coerceAtMost(2160),bps){p->status=tr("Video ${i+1}/${videos.size}: $p%","فيديو ${i+1}/${videos.size}: $p%")};original+=f.bytes
                    }
                    engine.record("Video export",videos.size,0);onChanged();tr("Original ${formatBytes(original)} → output ${formatBytes(saved)}","الأصلي ${formatBytes(original)} ← الناتج ${formatBytes(saved)}")
                }}}){Text(tr("Compress videos","ضغط الفيديوهات"))}
            }
            "Apps"->{
                Text(tr("Only visible launchable apps are listed. Size and last use require Usage access; private data is never deleted.","التطبيقات الظاهرة القابلة للتشغيل فقط. الحجم وآخر استخدام يحتاجان صلاحية الاستخدام؛ لا نحذف البيانات الخاصة."))
                OutlinedButton(onClick={runCatching{ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))}}){Text(tr("Open usage access settings","فتح إعدادات صلاحية الاستخدام"))}
                Button(enabled=!busy,onClick={runTask{apps=engine.apps();tr("Found ${apps.size} apps","تم العثور على ${apps.size} تطبيق")}}){Text(tr("Analyze visible apps","تحليل التطبيقات الظاهرة"))}
                apps.take(150).forEach{a->Card(Modifier.fillMaxWidth()){Column(Modifier.padding(10.dp)){
                    Text(a.name,fontWeight=FontWeight.Bold);Text(a.bytes?.let(::formatBytes)?:tr("Size unavailable","الحجم غير متاح"))
                    Text(tr("Last use: ","آخر استخدام: ")+(a.lastUsed?.takeIf{it>0}?.let{displayDate(it,ar)}?:"—"),style=MaterialTheme.typography.bodySmall)
                    Text(tr("Installed: ","التثبيت: ")+displayDate(a.installed,ar),style=MaterialTheme.typography.bodySmall)
                    Text(tr("Updated: ","التحديث: ")+displayDate(a.updated,ar),style=MaterialTheme.typography.bodySmall)
                    Row{TextButton(onClick={runCatching{ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:${a.pkg}")))}}){Text(tr("App settings","إعدادات التطبيق"))};TextButton(onClick={ctx.packageManager.getLaunchIntentForPackage(a.pkg)?.let{ctx.startActivity(it)}}){Text(tr("Open","فتح"))}}
                }}}
            }
            "Trash"->{
                if(allCopiesSelected)Text(tr("Keep at least one duplicate outside the selection.","احتفظ بنسخة واحدة من المتطابقات خارج التحديد."),color=MaterialTheme.colorScheme.error)
                Text(tr("Recoverable private backups still use storage. Uninstalling this app removes them. Permanently delete only after reviewing.","النسخ القابلة للاستعادة تستهلك مساحة. إزالة التطبيق تحذفها. الحذف النهائي بعد المراجعة فقط."))
                Button(enabled=!busy&&selected.isNotEmpty()&&!allCopiesSelected,onClick={confirm(tr("Back up and remove the selected originals? Ensure at least one important copy remains outside the trash.","حفظ نسخة احتياطية وإزالة الملفات الأصلية المحددة؟ تأكد من وجود نسخة مهمة خارج السلة.")){runTask{val n=engine.trashFiles(selected);onChanged();tr("Moved $n to private trash","تم نقل $n إلى السلة")}}}){Text(tr("Move selected to recoverable trash","نقل المحدد إلى سلة قابلة للاستعادة"))}
                trash.forEach{e->Card(Modifier.fillMaxWidth()){Column(Modifier.padding(10.dp)){
                    Text(e.name);Text(formatBytes(e.bytes))
                    Row{TextButton(enabled=!busy,onClick={choose{u->runTask{engine.restore(e,u);onChanged();tr("Restored","تمت الاستعادة")}}}){Text(tr("Restore","استعادة"))};TextButton(enabled=!busy,onClick={confirm(tr("Permanently delete this backup?","حذف هذه النسخة نهائيًا؟")){runTask{withContext(Dispatchers.IO){engine.purge(e)};tr("Backup deleted","تم حذف النسخة")}}}){Text(tr("Delete forever","حذف نهائي"))}}
                }}}
            }
            "Reports"->{
                Text(tr("Local activity history • up to 180 records","سجل النشاط المحلي • حتى 180 سجل"))
                Text(tr("Recorded deletion savings: ","مساحة الحذف المسجلة: ")+formatBytes(history.filter{it.kind=="Delete"}.sumOf{it.bytes}))
                listOf(1L,7L,30L).forEach{days->val h=history.filter{it.time>=System.currentTimeMillis()-days*86400000};Text(tr("Last $days days: ","آخر $days أيام: ")+formatBytes(h.filter{it.kind=="Delete"}.sumOf{it.bytes})+" • "+h.count{it.kind=="Scan"}+" "+tr("scans","فحص"))}
                history.take(30).forEach{e->Text("${displayDate(e.time,ar)} • ${translatedAction(e.kind,ar)} • ${e.files} • ${formatBytes(e.bytes)}",style=MaterialTheme.typography.bodySmall)}
                Row{Button(enabled=!busy,onClick={csv.launch("StorageAnalyzer-report.csv")}){Text("CSV")};Spacer(Modifier.width(8.dp));Button(enabled=!busy,onClick={pdf.launch("StorageAnalyzer-report.pdf")}){Text("PDF")}}
                TextButton(onClick={confirm(tr("Clear activity history?","مسح سجل النشاط؟")){engine.clearHistory();refresh()}}){Text(tr("Clear history","مسح السجل"))}
            }
        }
    }
}
