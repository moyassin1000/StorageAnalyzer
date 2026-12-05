package com.moyassin.storageanalyzer

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.provider.DocumentsContract
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.MobileAds
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.withLock
import androidx.compose.foundation.isSystemInDarkTheme
import kotlin.math.cos
import kotlin.math.sin

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { StorageApp() }
    }
}
private val Blue = Color(0xFF2563EB)
private val Cyan = Color(0xFF22D3EE)
private val Purple = Color(0xFF8B5CF6)

@Composable
private fun Intro(tr:(String,String)->String,onDone: () -> Unit) {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(Unit) { anim.animateTo(1f, tween(1900)); onDone() }
    val icons = listOf(Icons.Default.Folder, Icons.Default.Image, Icons.Default.VideoLibrary, Icons.Default.AudioFile, Icons.Default.Search, Icons.Default.Storage)
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF101A38),Color(0xFF24164B)))), contentAlignment=Alignment.Center) {
        Column(horizontalAlignment=Alignment.CenterHorizontally) {
            Box(Modifier.size(220.dp),contentAlignment=Alignment.Center) {
                icons.forEachIndexed { i, image ->
                    val theta = (i*60 + anim.value*120)*Math.PI/180
                    val radius = 80f * (1f-anim.value)
                    Box(Modifier.offset((cos(theta)*radius).dp,(sin(theta)*radius).dp)
                        .graphicsLayer { rotationZ = (i-3)*12f*(1-anim.value); alpha = (1-anim.value*0.68f) }
                        .size(66.dp).clip(RoundedCornerShape(18.dp)).background(listOf(Blue,Purple,Cyan)[i%3]),contentAlignment=Alignment.Center) {
                        Icon(image,null,tint=Color.White,modifier=Modifier.size(32.dp))
                    }
                }
                if(anim.value > .72f) {
                    Box(Modifier.graphicsLayer { alpha=((anim.value-.72f)/.28f).coerceIn(0f,1f) }.size(82.dp)
                        .clip(RoundedCornerShape(23.dp)).background(Brush.linearGradient(listOf(Blue,Purple))),contentAlignment=Alignment.Center) {
                        Icon(Icons.Default.Storage,null,tint=Color.White,modifier=Modifier.size(46.dp))
                    }
                }
            }
            Text(tr("Storage Analyzer","محلل مساحة التخزين"),color=Color.White,style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold)
            Text(tr("ANALYZE  •  MANAGE  •  CLEAN","حلّل • نظّم • نظّف"),color=Cyan,style=MaterialTheme.typography.labelMedium)
            Spacer(Modifier.height(24.dp))
            LinearProgressIndicator(progress={anim.value},modifier=Modifier.width(150.dp),color=Cyan,trackColor=Color(0xFF343B60))
        }
    }
}

@Composable
private fun StorageApp() {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("settings",0) }
    val systemLocale=androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language
    var language by remember { mutableStateOf(languageChoice(ctx)) }
    val arabic=if(language=="system")systemLocale=="ar" else language=="ar"
    var dark by remember { mutableStateOf(prefs.getBoolean("dark",false)) }
    var testAds by remember { mutableStateOf(prefs.getBoolean("testAds",false)) }
    val store=remember{PreferenceStore(ctx)}
    val options by store.preferences.collectAsState(initial=ScanPreferences())
    val settingsScope=rememberCoroutineScope()
    var intro by remember { mutableStateOf(true) }
    val tr: (String,String)->String = { e,a -> if(arabic) a else e }
    val effectiveDark=when(options.theme){"Dark"->true;"Light"->false;else->isSystemInDarkTheme()}
    val accent=when(options.accent){"Purple"->Purple;"Green"->Color(0xFF059669);"Cyan"->Color(0xFF0891B2);else->Blue}
    val scheme = if(effectiveDark) darkColorScheme(primary=accent,secondary=Cyan) else lightColorScheme(primary=accent,secondary=Purple)
    MaterialTheme(colorScheme=scheme,shapes=Shapes(extraSmall=RoundedCornerShape(8.dp),small=RoundedCornerShape(12.dp),medium=RoundedCornerShape(16.dp),large=RoundedCornerShape(20.dp),extraLarge=RoundedCornerShape(28.dp))) {
        CompositionLocalProvider(LocalLayoutDirection provides if(arabic) LayoutDirection.Rtl else LayoutDirection.Ltr) {
            if(intro && !options.reducedMotion) Intro(tr) { intro=false } else Home(arabic,effectiveDark,testAds,tr,language,
                { language=it; setLanguageChoice(ctx,it) },
                { dark=it; settingsScope.launch{store.appearance(if(it)"Dark" else "Light",options.accent,options.reducedMotion)}; prefs.edit().putBoolean("dark",it).apply() },
                { testAds=it; prefs.edit().putBoolean("testAds",it).apply() })
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Home(arabic:Boolean,dark:Boolean,testAds:Boolean,tr:(String,String)->String,
                 language:String,onLanguage:(String)->Unit,onTheme:(Boolean)->Unit,onAds:(Boolean)->Unit) {
    val ctx = LocalContext.current
    val ads=rememberAppAds(BuildConfig.ADMOB_LIVE || testAds)
    fun formatBytes(n:Long)=displayBytes(n,arabic)
    val scope = rememberCoroutineScope()
    val scanner = remember { Scanner(ctx) }
    val engine = remember { AdvancedEngine(ctx) }
    val store=remember{PreferenceStore(ctx)}
    val config by store.preferences.collectAsState(initial=ScanPreferences())
    val snapshots by remember{ScanDatabase.get(ctx).snapshots().observe()}.collectAsState(initial=emptyList())
    var scanAll by remember{mutableStateOf(false)}
    var progress by remember{mutableStateOf<Float?>(null)}
    var manageRoots by remember{mutableStateOf(false)}
    var mediaOverview by remember{mutableStateOf(false)}
    var preview by remember { mutableStateOf<StorageFile?>(null) }
    var sort by remember { mutableStateOf("Size") }
    var customSize by remember { mutableStateOf("") }
    var grid by remember { mutableStateOf(false) }
    var extension by remember { mutableStateOf("") }
    var days by remember { mutableStateOf("") }
    var minMb by remember { mutableStateOf("") }
    var maxMb by remember { mutableStateOf("") }
    val filePrefs=remember{ctx.getSharedPreferences("file_search",0)}
    var searchHistory by remember{mutableStateOf(filePrefs.getString("recent","").orEmpty().split("\n").filter{it.isNotBlank()})}
    var reminder by remember { mutableStateOf(ctx.getSharedPreferences("settings",0).getBoolean("reminder",false)) }
    val notifyPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if(!granted){reminder=false;ctx.getSharedPreferences("settings",0).edit().putBoolean("reminder",false).apply();scheduleReminder(ctx,false)} }
    var root by remember { mutableStateOf<Uri?>(engine.savedRoot()) }
    var result by remember { mutableStateOf<ScanResult?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }
    var busy by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var page by remember { mutableStateOf(0) }
    var toolMode by remember { mutableStateOf("Review") }
    var help by remember { mutableStateOf(false) }
    var advancedBusy by remember { mutableStateOf(false) }
    fun openTool(mode:String){toolMode=mode;page=5}
    var filter by remember { mutableStateOf("All") }
    var search by remember { mutableStateOf("") }
    fun saveSearch(){val s=search.trim();if(s.isNotBlank()){searchHistory=(listOf(s)+searchHistory.filter{it!=s}).take(8);filePrefs.edit().putString("recent",searchHistory.joinToString("\n")).apply()}}
    var threshold by remember { mutableStateOf(50L) }
    LaunchedEffect(config.largeMb){threshold=config.largeMb}
    var selection by remember { mutableStateOf(setOf<Uri>()) }
    var confirm by remember { mutableStateOf(false) }
    var stats by remember { mutableStateOf(deviceStats()) }
    var message by remember { mutableStateOf("") }
    fun start(uri:Uri,all:Boolean=scanAll) {
        if(busy) return
        job?.cancel()
        root=uri; scanAll=all; selection=emptySet(); result=null; busy=true; progress=null; message=""
        status=tr("Scanning…","جاري الفحص…")
        job=scope.launch {
            try {
                val prefs=store.preferences.first()
                val roots=if(all)(prefs.roots.map(Uri::parse)+uri).distinct() else listOf(uri)
                result=ScanCoordinator.lock.withLock{scanner.scan(roots) { count,phase ->
                    withContext(Dispatchers.Main) {
                        val total=phase.substringAfterLast("/","").toIntOrNull()
                        progress=total?.takeIf{it>0}?.let{count.toFloat()/it}
                        status=if(phase=="Scanning") tr("Files scanned: $count","الملفات المفحوصة: $count") else tr("Duplicate checks: $count${total?.let{"/$it"}.orEmpty()}","فحص التكرار: $count${total?.let{"/$it"}.orEmpty()}")
                    }
                }}
                stats=deviceStats()
                result?.let { engine.record("Scan",it.files.size,it.files.sumOf{f->f.bytes});ScanCoordinator.save(ctx,ScanCoordinator.snapshot(it,"Manual",roots.size,prefs.largeMb,stats.second));if(prefs.notifyComplete)notifyStorage(ctx,102,tr("Scan complete","اكتمل الفحص"),tr("Files: ${it.files.size}","الملفات: ${it.files.size}")) }
            } catch(e:CancellationException) { throw e }
            catch(e:Exception) { message=tr("Cannot access folder. Choose it again.","تعذر الوصول للمجلد. اختره مرة أخرى.") }
            finally { busy=false }
        }
    }
    val pick=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if(uri!=null) {
            try { ctx.contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) } catch(_:Exception) {}
            engine.saveRoot(uri)
            scope.launch{if(ctx.contentResolver.persistedUriPermissions.any{it.uri==uri&&it.isReadPermission})store.addRoot(uri);start(uri,false)}
        }
    }
    if(manageRoots) AlertDialog(onDismissRequest={manageRoots=false},title={Text(tr("Saved folders","المجلدات المحفوظة"))},text={Column(Modifier.heightIn(max=350.dp).verticalScroll(rememberScrollState())){config.roots.forEach{u->Row(verticalAlignment=Alignment.CenterVertically){Text(Uri.parse(u).lastPathSegment?:u,Modifier.weight(1f));TextButton(onClick={scope.launch{store.removeRoot(u);runCatching{val p=ctx.contentResolver.persistedUriPermissions.firstOrNull{it.uri.toString()==u};if(p!=null){val flags=(if(p.isReadPermission)Intent.FLAG_GRANT_READ_URI_PERMISSION else 0) or (if(p.isWritePermission)Intent.FLAG_GRANT_WRITE_URI_PERMISSION else 0);ctx.contentResolver.releasePersistableUriPermission(p.uri,flags)}};if(root?.toString()==u)root=null;result=null;selection=emptySet()}}){Text(tr("Forget","إزالة"))}}}}},confirmButton={TextButton(onClick={manageRoots=false;pick.launch(null)}){Text(tr("Add folder","إضافة مجلد"))}},dismissButton={TextButton(onClick={manageRoots=false}){Text(tr("Close","إغلاق"))}})
    if(mediaOverview) MediaOverview(tr){mediaOverview=false}
    if(help)HelpCenter(tr){help=false}
    val files=result?.files.orEmpty()
    val duplicates=result?.duplicates.orEmpty()
    val selectedFiles=files.filter { it.uri in selection }
    val canDelete=selectedFiles.isNotEmpty() && !busy && !deleting
    val allCopiesSelected=duplicates.any { group -> group.all { it.uri in selection } }
    val navIcons=listOf(Icons.Default.Home,Icons.Default.Analytics,Icons.Default.DeleteSweep,Icons.Default.Folder,Icons.Default.Settings)
    val navNames=listOf(tr("Home","الرئيسية"),tr("Analyze","تحليل"),tr("Cleaner","تنظيف"),tr("Files","الملفات"),tr("Settings","الإعدادات"))
    fun externalOpen(file:StorageFile) {
        try { ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(file.uri,file.mime.ifBlank { "*/*" }).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)) }
        catch(e:Exception) { message=tr("No app available to preview this file.","لا يوجد تطبيق مناسب لعرض الملف.") }
    }
    fun open(file:StorageFile) { preview=file }
    preview?.let { f->FilePreview(f,tr,{preview=null},{externalOpen(f)}) }
    if(confirm) AlertDialog(onDismissRequest={confirm=false},title={Text(tr("Permanently delete?","حذف نهائي؟"))},
        text={Text(tr("Delete ${selectedFiles.size} files (${formatBytes(selectedFiles.sumOf{it.bytes})})? This may not be reversible.","حذف ${selectedFiles.size} ملف (${formatBytes(selectedFiles.sumOf{it.bytes})})؟ قد لا يمكن الاستعادة."))},
        confirmButton={TextButton(onClick={
            confirm=false; deleting=true
            val snapshot=selectedFiles.toList()
            scope.launch {
                try {
                    val removed=withContext(Dispatchers.IO) {
                        snapshot.filter { file -> try { DocumentsContract.deleteDocument(ctx.contentResolver,file.uri) } catch(_:Exception) { false } }
                    }
                    val deleted=removed.size
                    engine.record("Delete",deleted,removed.sumOf{it.bytes})
                    selection=emptySet()
                    root?.let { start(it) }
                    message=tr("Deleted $deleted of ${snapshot.size} files.","تم حذف $deleted من ${snapshot.size} ملف.")
                } finally { deleting=false }
            }
        }) {Text(tr("Delete","حذف"))}},dismissButton={TextButton(onClick={confirm=false}){Text(tr("Cancel","إلغاء"))}})
    Scaffold(topBar={TopAppBar(title={Column { Text(tr("Storage Analyzer","محلل مساحة التخزين"),fontWeight=FontWeight.Bold); Text("V1.5 • Build 6",style=MaterialTheme.typography.labelSmall) }},
        navigationIcon={if(page==5)IconButton(enabled=!advancedBusy,onClick={page=0}){Icon(Icons.Default.Home,tr("Home","الرئيسية"))}},actions={IconButton(enabled=!advancedBusy&&!busy&&!deleting,onClick={help=true}){Icon(Icons.Default.HelpOutline,tr("Help","المساعدة"))};IconButton(onClick={root?.let{start(it)}},enabled=root!=null && !busy && !deleting && !advancedBusy){Icon(Icons.Default.Refresh,tr("Rescan","إعادة الفحص"))}})},
        bottomBar={
            Column {
                if(page in 1..3&&selectedFiles.isNotEmpty()){
                    Surface(tonalElevation=4.dp,shadowElevation=3.dp){
                        Column(Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
                            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text(tr("Selected: ${selectedFiles.size}","المحدد: ${selectedFiles.size}")+" • "+formatBytes(selectedFiles.sumOf{it.bytes}),Modifier.weight(1f),fontWeight=FontWeight.SemiBold);IconButton(onClick={selection=emptySet()},enabled=!deleting){Icon(Icons.Default.Close,tr("Clear selection","إلغاء التحديد"))}}
                            if(allCopiesSelected)Text(tr("Keep one copy of every duplicate group.","احتفظ بنسخة واحدة من كل مجموعة تكرار."),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.error)
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                                OutlinedButton(onClick={openTool("Files")},enabled=!busy&&!deleting,modifier=Modifier.weight(1f)){Icon(Icons.Default.FolderCopy,null);Spacer(Modifier.width(5.dp));Text(tr("Manage","إدارة"))}
                                Button(onClick={confirm=true},enabled=canDelete&&!allCopiesSelected,modifier=Modifier.weight(1f),colors=ButtonDefaults.buttonColors(containerColor=MaterialTheme.colorScheme.error,contentColor=MaterialTheme.colorScheme.onError)){Icon(Icons.Default.DeleteOutline,null);Spacer(Modifier.width(5.dp));Text(tr("Review delete","مراجعة الحذف"))}
                            }
                        }
                    }
                }
                NavigationBar(containerColor=MaterialTheme.colorScheme.surfaceContainer) { navNames.forEachIndexed { i,label -> NavigationBarItem(selected=page==i,onClick={page=i},enabled=!advancedBusy,icon={Icon(navIcons[i],null)},label={Text(label,maxLines=1,style=MaterialTheme.typography.labelSmall)}) } }
            }
        }) { padding ->
        if(page==5){ Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp)) {
            if(busy || deleting) { Text(tr("Wait for the current operation to complete.","انتظر انتهاء العملية الحالية.")); LinearProgressIndicator(Modifier.fillMaxWidth()) }
            else AdvancedTools(files,selectedFiles,root,tr,{root?.let{start(it)}},{open(it)},{selection=it;filter="All";search="";extension="";days="";minMb="";maxMb="";page=3},toolMode,{toolMode=it},{advancedBusy=it},allCopiesSelected,{page=3;filter="All";search="";extension="";days="";minMb="";maxMb=""})
        } } else LazyColumn(Modifier.fillMaxSize().padding(padding),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            if(message.isNotEmpty()) item { Card(Modifier.fillMaxWidth()){Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically){Text(message,Modifier.weight(1f));IconButton(onClick={message=""}){Icon(Icons.Default.Close,null)}}} }
            if(busy) item { Card { Column(Modifier.fillMaxWidth().padding(16.dp)){Text(status);val fraction=progress;if(fraction==null)LinearProgressIndicator(Modifier.fillMaxWidth())else LinearProgressIndicator(progress={fraction.coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth());TextButton(onClick={job?.cancel()}){Text(tr("Cancel scan","إيقاف الفحص"))}} } }
            if(deleting) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            when(page) {
                0 -> {
                    item {
                        Card(colors=CardDefaults.cardColors(containerColor=Color(0xFF172554)),modifier=Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(20.dp)) {
                                Text(tr("Internal storage","التخزين الداخلي"),color=Color.White,style=MaterialTheme.typography.titleMedium)
                                val used=(stats.first-stats.second).coerceAtLeast(0)
                                val pct=if(stats.first>0) used.toFloat()/stats.first else 0f
                                Text(formatBytes(stats.second),color=Cyan,style=MaterialTheme.typography.headlineLarge,fontWeight=FontWeight.Bold)
                                Text(tr("free of ${formatBytes(stats.first)}","متاح من ${formatBytes(stats.first)}"),color=Color.White)
                                Spacer(Modifier.height(12.dp))
                                LinearProgressIndicator(progress={pct.coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth(),color=when{pct>=.9f->Color(0xFFFF6565);pct>=.75f->Color(0xFFFFA740);pct>=.5f->Color(0xFFFFD45E);else->Color(0xFF4ADE80)},trackColor=Color(0xFF344567))
                                Text(tr("Used ${(pct*100).toInt()}%","مستخدم ${(pct*100).toInt()}%"),color=Color.White)
                            }
                        }
                    }
                    item { Button(onClick={pick.launch(null)},enabled=!busy&&!deleting,modifier=Modifier.fillMaxWidth().heightIn(min=56.dp),shape=RoundedCornerShape(18.dp)){Icon(Icons.Default.FolderOpen,null);Spacer(Modifier.width(8.dp));Text(tr("Choose folder & scan","اختيار مجلد وفحصه"))} }
                    item { Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){OutlinedButton(onClick={manageRoots=true},enabled=!busy&&!deleting,modifier=Modifier.weight(1f)){Text(tr("Saved folders","المجلدات"))};OutlinedButton(onClick={config.roots.firstOrNull()?.let{start(Uri.parse(it),true)}},enabled=config.roots.isNotEmpty()&&!busy&&!deleting,modifier=Modifier.weight(1f)){Text(tr("Scan all saved","فحص الكل"))}} }
                    item { OutlinedButton(onClick={mediaOverview=true},enabled=!busy&&!deleting,modifier=Modifier.fillMaxWidth()){Text(tr("Device media overview","تحليل وسائط الجهاز"))} }
                    item { snapshots.firstOrNull()?.let{s->Text(tr("Last saved scan: ","آخر فحص محفوظ: ")+displayDate(s.time,arabic)+" • "+s.files+" • "+formatBytes(s.bytes),style=MaterialTheme.typography.bodySmall)} }
                    item { GuidedHome(files,duplicates,result!=null,!busy&&!deleting,if(stats.first>0)(stats.first-stats.second).toFloat()/stats.first else 0f,arabic,tr,{page=1},{page=2},{openTool("Review")},{mediaOverview=true},{page=3},{openTool("Media")},{openTool("Apps")},{openTool("Reports")},{openTool("Trash")},{help=true}) }
                    if(!busy&&!deleting&&preview==null&&!manageRoots&&!mediaOverview&&!help&&!confirm&&selection.isEmpty())item{ManagedBanner(ads,tr)}
                    item { Text(tr("Device totals above; results below cover selected accessible folders only.","إجمالي الجهاز بالأعلى؛ النتائج تخص المجلدات المختارة المتاحة فقط."),style=MaterialTheme.typography.bodySmall) }
                    item { if(files.isNotEmpty()) CategoryRing(files,tr) }
                    item { Metric(tr("Scanned files","الملفات المفحوصة"),"${files.size}",Icons.Default.Folder) }
                    item { Metric(tr("Scanned size","الحجم المفحوص"),formatBytes(files.sumOf{it.bytes}),Icons.Default.Storage) }
                    item { Metric(tr("Duplicate groups","مجموعات التكرار"),"${duplicates.size}",Icons.Default.ContentCopy) }
                    item { Metric(tr("Potential duplicate savings","مساحة التكرار المحتملة"),formatBytes(duplicates.sumOf { g -> g.drop(1).sumOf{it.bytes} }),Icons.Default.DeleteSweep) }
                    if((result?.skipped?:0)>0) item {Text(tr("Unreadable items or hash errors: ${result?.skipped}","عناصر تعذر فحصها: ${result?.skipped}"))}
                }
                1 -> {
                    item { SectionHeading(tr("Storage analysis","تحليل التخزين"),tr("Categories and large files in scanned folders.","الفئات والملفات الكبيرة داخل المجلدات المفحوصة.")) }
                    if(files.isEmpty()) item {Text(tr("Choose and scan a folder first.","اختر مجلدًا وافحصه أولًا."))}
                    val total=files.sumOf{it.bytes}
                    files.groupBy{it.kind}.entries.sortedByDescending{it.value.sumOf{f->f.bytes}}.forEach { (kind,group) ->
                        item { Card(Modifier.fillMaxWidth().clickable{filter=kind;page=3}){Column(Modifier.padding(16.dp)){
                            Text(kindLabel(kind,tr),fontWeight=FontWeight.Bold)
                            Text("${group.size} • ${formatBytes(group.sumOf{it.bytes})}")
                            LinearProgressIndicator(progress={if(total>0) group.sumOf{it.bytes}.toFloat()/total else 0f},modifier=Modifier.fillMaxWidth())
                        }} }
                    }
                    item {Text(tr("Largest files","الملفات الأكبر"),style=MaterialTheme.typography.titleLarge)}
                    item { Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){listOf(10L,50L,100L,500L,1024L).forEach{n-> FilterChip(selected=threshold==n,onClick={threshold=n},label={Text(formatBytes(n*1024*1024),style=MaterialTheme.typography.labelSmall)})}} }
                    item { OutlinedTextField(value=customSize,onValueChange={customSize=normalizeDigits(it).filter(Char::isDigit).take(6)},label={Text(tr("Custom minimum MB (optional)","حد أدنى مخصص بالميجابايت"))},singleLine=true,modifier=Modifier.fillMaxWidth()) }
                    if(result!=null&&!busy&&!deleting&&selection.isEmpty()&&preview==null&&!help&&!confirm){item{ManagedNative(ads,tr)};item{OutlinedButton(onClick={page=0;ads.finishReview()},modifier=Modifier.fillMaxWidth()){Icon(Icons.Default.CheckCircle,null);Spacer(Modifier.width(8.dp));Text(tr("Finish review","إنهاء المراجعة"))}}}
                    items(files.filter{it.bytes>=(customSize.toLongOrNull()?:threshold)*1024*1024},key={"large:"+it.uri}){f-> FileRow(f,arabic,f.uri in selection,{selection=toggle(selection,f.uri)}, {open(f)})}
                }
                2 -> {
                    item {SectionHeading(tr("Safe cleanup","التنظيف الآمن"),tr("Review each group before deleting.","راجع كل مجموعة قبل الحذف."))}
                    item {ToolGrid(listOf(ToolShortcut(tr("Smart review","مراجعة ذكية"),tr("Old and large files","الملفات القديمة والكبيرة"),Icons.Default.CleaningServices,Color(0xFF059669),!busy&&!deleting,{openTool("Review")}),ToolShortcut(tr("Recoverable trash","سلة قابلة للاستعادة"),tr("Restore backups","استعادة النسخ"),Icons.Default.RestoreFromTrash,Color(0xFF64748B),!busy&&!deleting,{openTool("Trash")})))}
                    item {Text(tr("Exact duplicates","الملفات المتطابقة"),style=MaterialTheme.typography.titleLarge)}
                    item {Text(tr("SHA-256 verified. Keep at least one copy per group.","تم التحقق بـ SHA-256. احتفظ بنسخة واحدة على الأقل."))}
                    if(duplicates.isEmpty()) item {Text(tr("No verified duplicates in the scanned folder.","لا توجد ملفات متطابقة مؤكدة في المجلد."))}
                    if(duplicates.isNotEmpty()) item {OutlinedButton(onClick={selection=duplicates.flatMap{it.drop(1)}.map{it.uri}.toSet()},enabled=!busy&&!deleting){Text(tr("Suggest extra copies","اقتراح النسخ الزائدة"))}}
                    duplicates.forEachIndexed{i,group ->
                        item {Text(tr("Group ${i+1} • ${formatBytes(group.first().bytes)} each","مجموعة ${i+1} • ${formatBytes(group.first().bytes)} لكل ملف"),fontWeight=FontWeight.Bold)}
                        items(group,key={"dup:"+it.uri}){f-> FileRow(f,arabic,f.uri in selection,{selection=toggle(selection,f.uri)},{open(f)})}
                    }
                }
                3 -> {
                    item {OutlinedTextField(value=search,onValueChange={search=it},label={Text(tr("Search files","البحث عن الملفات"))},leadingIcon={Icon(Icons.Default.Search,null)},trailingIcon={IconButton(onClick={saveSearch()}){Icon(Icons.Default.BookmarkAdd,tr("Save search","حفظ البحث"))}},modifier=Modifier.fillMaxWidth(),singleLine=true)}
                    if(searchHistory.isNotEmpty())item{Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){searchHistory.forEach{term->AssistChip(onClick={search=term},label={Text(term)})};TextButton(onClick={searchHistory=emptyList();filePrefs.edit().remove("recent").apply()}){Text(tr("Clear searches","مسح البحث"))}}}
                    item { Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){listOf("All","Images","Videos","Audio","Documents","APK","Archives","Other").forEach{kind->FilterChip(selected=filter==kind,onClick={filter=kind},label={Text(kindLabel(kind,tr))})}} }
                    item { Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){OutlinedTextField(value=extension,onValueChange={extension=it},label={Text(tr("Extension","الامتداد"))},singleLine=true,modifier=Modifier.weight(1f));OutlinedTextField(value=days,onValueChange={days=normalizeDigits(it).filter(Char::isDigit).take(4)},label={Text(tr("Older than days","أقدم من أيام"))},singleLine=true,modifier=Modifier.weight(1f))} }
                    item {Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){OutlinedTextField(value=minMb,onValueChange={minMb=normalizeDigits(it).filter(Char::isDigit).take(7)},label={Text(tr("Min MB","أقل حجم م.ب"))},modifier=Modifier.weight(1f),singleLine=true);OutlinedTextField(value=maxMb,onValueChange={maxMb=normalizeDigits(it).filter(Char::isDigit).take(7)},label={Text(tr("Max MB","أكبر حجم م.ب"))},modifier=Modifier.weight(1f),singleLine=true)} }
                    item { Setting(tr("Grid gallery","معرض شبكي"),grid){grid=it} }
                    item { Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){listOf("Size" to tr("Size","الحجم"),"Name" to tr("Name","الاسم"),"Date" to tr("Date","التاريخ")).forEach{(k,v)->FilterChip(selected=sort==k,onClick={sort=k},label={Text(v)})}} }
                    val filtered=files.filter{(filter=="All"||it.kind==filter)&&(it.name.contains(search,true)||it.path.contains(search,true))&&(extension.isBlank()||it.name.substringAfterLast('.',"").equals(extension.trimStart('.'),true))&&(days.toLongOrNull()?.let{d->it.modified>0&&it.modified<System.currentTimeMillis()-d*86400000}?:true)&&(minMb.toLongOrNull()?.let{n->it.bytes>=n*1048576}?:true)&&(maxMb.toLongOrNull()?.let{n->it.bytes<=n*1048576}?:true)}.let{when(sort){"Name"->it.sortedBy{f->f.name.lowercase()};"Date"->it.sortedByDescending{f->f.modified};else->it.sortedByDescending{f->f.bytes}}}
                    item{Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){Text(tr("Results: ${filtered.size}","النتائج: ${filtered.size}"),Modifier.weight(1f));TextButton(enabled=filtered.isNotEmpty()&&!busy&&!deleting,onClick={selection=selection+filtered.map{it.uri};saveSearch()}){Text(tr("Select results","تحديد النتائج"))};TextButton(onClick={search="";extension="";days="";minMb="";maxMb="";filter="All"}){Text(tr("Reset","إعادة ضبط"))}} }
                    if(grid) items(filtered.chunked(2),key={g->"grid:"+g.first().uri}){g->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){g.forEach{f->Box(Modifier.weight(1f)){GalleryTile(f,arabic,f.uri in selection,{selection=toggle(selection,f.uri)},{open(f)})}};if(g.size==1)Spacer(Modifier.weight(1f))}} else items(filtered,key={"file:"+it.uri}){f->FileRow(f,arabic,f.uri in selection,{selection=toggle(selection,f.uri)},{open(f)})}
                }
                4 -> {
                    item {SectionHeading(tr("Settings","الإعدادات"),tr("Personalize and control the application.","خصص التطبيق وتحكم في إمكانياته."))}
                    item { Column { Text(tr("App language","لغة التطبيق"),style=MaterialTheme.typography.titleMedium);Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){listOf("system" to tr("Device language","لغة الجهاز"),"ar" to "العربية","en" to "English").forEach{(k,v)->FilterChip(selected=language==k,onClick={onLanguage(k)},label={Text(v)})}} } }
                    item {Setting(tr("Dark mode","الوضع الليلي"),dark,onTheme)}
                    item { EnhancedSettings(config,tr,store) }
                    item { SnapshotHistory(snapshots,tr){scope.launch{ScanDatabase.get(ctx).snapshots().clear()}} }
                    item { Setting(tr("Daily storage reminder","تذكير يومي بالمساحة"),reminder){enabled->reminder=enabled;ctx.getSharedPreferences("settings",0).edit().putBoolean("reminder",enabled).apply();scheduleReminder(ctx,enabled);if(enabled&&android.os.Build.VERSION.SDK_INT>=33)notifyPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)} }
                    if(!busy&&!deleting&&!advancedBusy)item { Card(Modifier.fillMaxWidth()){Column(Modifier.padding(16.dp)){AdPreferences(ads,testAds,onAds,tr)}} }
                    item {Text(tr("File scanning and hashing stay on your phone. Only selected folders can be accessed. No account is required. Test ads may use network/device data when enabled.","فحص الملفات يتم على هاتفك فقط. الوصول للمجلدات المختارة فقط. لا يلزم حساب. الإعلانات التجريبية قد تستخدم بيانات الشبكة والجهاز عند تفعيلها."))}
                    item { CommercialSettings(tr) }
                    item { TextButton(onClick={openTool("Review")}){Text(tr("Advanced tools","الأدوات المتقدمة"))} }
                    item { TextButton(onClick={help=true}){Icon(Icons.Default.HelpOutline,null);Spacer(Modifier.width(8.dp));Text(tr("Help center","مركز المساعدة"))} }
                    item { TextButton(onClick={try{ctx.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("market://details?id="+ctx.packageName)))}catch(_:Exception){message=tr("Listing not published yet","لم يُنشر التطبيق بعد")}}){Text(tr("Rate app","تقييم التطبيق"))} }
                    item { TextButton(onClick={ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,"Storage Analyzer"),tr("Share app","مشاركة التطبيق")))}){Text(tr("Share app","مشاركة التطبيق"))} }
                    item {Text(tr("Storage Analyzer V1.5 Build 6","محلل مساحة التخزين • الإصدار 1.5 (6)"),style=MaterialTheme.typography.labelLarge)}
                }
            }

        }
    }
}
private fun toggle(selected:Set<Uri>,uri:Uri)=if(uri in selected)selected-uri else selected+uri
private fun deviceStats():Pair<Long,Long> = try { val s=StatFs(Environment.getDataDirectory().path);s.totalBytes to s.availableBytes } catch(_:Exception){0L to 0L}
private fun kindLabel(kind:String,tr:(String,String)->String)=when(kind){
    "APK"->tr("App installers","ملفات تثبيت التطبيقات");
    "Images"->tr("Images","الصور");"Videos"->tr("Videos","الفيديوهات");"Audio"->tr("Audio","الصوتيات");"Documents"->tr("Documents","المستندات");"Archives"->tr("Archives","المضغوطات");"Other"->tr("Other","أخرى");"All"->tr("All","الكل");else->kind
}
@Composable private fun Metric(label:String,value:String,icon:androidx.compose.ui.graphics.vector.ImageVector){
    Card(Modifier.fillMaxWidth()){Row(Modifier.padding(16.dp),verticalAlignment=Alignment.CenterVertically){Icon(icon,null,tint=MaterialTheme.colorScheme.primary);Spacer(Modifier.width(12.dp));Text(label,Modifier.weight(1f));Text(value,fontWeight=FontWeight.Bold)}}
}
@Composable private fun FileRow(f:StorageFile,arabic:Boolean,checked:Boolean,onCheck:()->Unit,onOpen:()->Unit){
    Card(Modifier.fillMaxWidth()){Row(Modifier.padding(8.dp),verticalAlignment=Alignment.CenterVertically){
        Checkbox(checked=checked,onCheckedChange={onCheck()})
        val symbol=when(f.kind){"Images"->Icons.Default.Image;"Videos"->Icons.Default.VideoFile;"Audio"->Icons.Default.AudioFile;"Archives"->Icons.Default.FolderZip;"APK"->Icons.Default.Android;"Documents"->Icons.Default.Description;else->Icons.Default.InsertDriveFile}
        Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.secondaryContainer),contentAlignment=Alignment.Center){Icon(symbol,null,tint=MaterialTheme.colorScheme.onSecondaryContainer)}
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f).clickable(onClick=onOpen)){Text(f.name,fontWeight=FontWeight.SemiBold,maxLines=2);Text(f.path,style=MaterialTheme.typography.bodySmall,maxLines=2,color=MaterialTheme.colorScheme.onSurfaceVariant);Text(displayBytes(f.bytes,arabic),style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.primary)}
        IconButton(onClick=onOpen){Icon(Icons.Default.OpenInNew,if(arabic)"فتح" else "Open")}
    }}
}
@Composable private fun Setting(label:String,value:Boolean,onChange:(Boolean)->Unit){
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text(label,Modifier.weight(1f));Switch(checked=value,onCheckedChange=onChange)}
}
