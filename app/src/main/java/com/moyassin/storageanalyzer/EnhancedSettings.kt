package com.moyassin.storageanalyzer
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
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable fun EnhancedSettings(config:ScanPreferences,tr:(String,String)->String,store:PreferenceStore){
    val ctx=LocalContext.current;val scope=rememberCoroutineScope()
    var hours by remember(config.interval){mutableStateOf(config.interval.toString())}
    var large by remember(config.largeMb){mutableStateOf(config.largeMb.toString())}
    var reset by remember{mutableStateOf(false)}
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){}
    fun requestNotifications(){if(android.os.Build.VERSION.SDK_INT>=33)permission.launch(android.Manifest.permission.POST_NOTIFICATIONS)}
    fun schedule(enabled:Boolean,h:Long=config.interval,charging:Boolean=config.wifiPower){scope.launch{store.schedule(enabled,h,charging);scheduleFolderScan(ctx,enabled,h,charging)}}
    fun notify(low:Boolean=config.notifyLow,findings:Boolean=config.notifyFindings,complete:Boolean=config.notifyComplete,mb:Long=config.largeMb){scope.launch{store.notifications(low,findings,complete,mb)}}
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text(tr("Appearance","المظهر"),style=MaterialTheme.typography.titleMedium)
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){listOf("System" to tr("System","النظام"),"Light" to tr("Light","فاتح"),"Dark" to tr("Dark","داكن")).forEach{(k,v)->FilterChip(selected=config.theme==k,onClick={scope.launch{store.appearance(k,config.accent,config.reducedMotion)}},label={Text(v)})}}
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){listOf("Blue" to tr("Blue","أزرق"),"Purple" to tr("Purple","بنفسجي"),"Green" to tr("Green","أخضر"),"Cyan" to tr("Cyan","سماوي")).forEach{(k,v)->FilterChip(selected=config.accent==k,onClick={scope.launch{store.appearance(config.theme,k,config.reducedMotion)}},label={Text(v)})}}
        ToggleRow(tr("Reduce startup animation","تقليل حركة بدء التشغيل"),config.reducedMotion){scope.launch{store.appearance(config.theme,config.accent,it)}}
        HorizontalDivider()
        Text(tr("Scheduled folder scans","الفحص الدوري للمجلدات"),style=MaterialTheme.typography.titleMedium)
        Text(tr("Read-only scans of saved folders. Android chooses execution time; large scans may exceed the background time limit. No automatic deletion.","فحص للقراءة فقط للمجلدات المحفوظة. يحدد Android وقت التشغيل؛ قد تتجاوز الفحوص الكبيرة المهلة. لا حذف تلقائي."))
        ToggleRow(tr("Enable periodic scan","تفعيل الفحص الدوري"),config.periodic){if(it)requestNotifications();schedule(it)}
        ToggleRow(tr("Scan only when charging","الفحص أثناء الشحن فقط"),config.wifiPower){schedule(config.periodic,charging=it)}
        OutlinedTextField(value=hours,onValueChange={hours=normalizeDigits(it).filter(Char::isDigit).take(3)},label={Text(tr("Interval hours (6–168)","الفاصل بالساعات (6–168)"))},singleLine=true)
        OutlinedButton(onClick={schedule(config.periodic,hours.toLongOrNull()?.coerceIn(6,168)?:24)}){Text(tr("Save interval","حفظ الفاصل"))}
        Text(tr("Notifications","الإشعارات"),style=MaterialTheme.typography.titleMedium)
        ToggleRow(tr("Low storage warning","تنبيه انخفاض المساحة"),config.notifyLow){if(it)requestNotifications();notify(low=it)}
        ToggleRow(tr("More large files or duplicate groups","زيادة الملفات الكبيرة أو التكرارات"),config.notifyFindings){if(it)requestNotifications();notify(findings=it)}
        ToggleRow(tr("Scan completed","اكتمال الفحص"),config.notifyComplete){if(it)requestNotifications();notify(complete=it)}
        OutlinedTextField(value=large,onValueChange={large=normalizeDigits(it).filter(Char::isDigit).take(6)},label={Text(tr("Large file threshold MB","حد الملفات الكبيرة بالميجابايت"))},singleLine=true)
        OutlinedButton(onClick={notify(mb=large.toLongOrNull()?.coerceIn(10,100000)?:50)}){Text(tr("Save threshold","حفظ الحد"))}
        TextButton(onClick={reset=true}){Text(tr("Reset scan and appearance preferences","استعادة إعدادات الفحص والمظهر"))}
    }
    if(reset)AlertDialog(onDismissRequest={reset=false},title={Text(tr("Reset preferences?","استعادة الإعدادات؟"))},text={Text(tr("Saved folders and files are preserved. Periodic scans will be disabled.","لن تتأثر المجلدات والملفات. سيتم إيقاف الفحص الدوري."))},confirmButton={TextButton(onClick={reset=false;scope.launch{store.reset();scheduleFolderScan(ctx,false,24,true)}}){Text(tr("Reset","استعادة"))}},dismissButton={TextButton(onClick={reset=false}){Text(tr("Cancel","إلغاء"))}})
}
@Composable private fun ToggleRow(label:String,checked:Boolean,change:(Boolean)->Unit){Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text(label,Modifier.weight(1f));Switch(checked=checked,onCheckedChange=change)}}
@Composable fun SnapshotHistory(rows:List<ScanSnapshot>,tr:(String,String)->String,onClear:()->Unit){
    var confirm by remember{mutableStateOf(false)}
    Column(verticalArrangement=Arrangement.spacedBy(5.dp)){
        Text(tr("Saved scan history","سجل الفحوص المحفوظة"),style=MaterialTheme.typography.titleMedium)
        if(rows.isEmpty())Text(tr("No completed scans yet.","لا توجد فحوص مكتملة."))
        rows.take(10).forEach{s->Card(Modifier.fillMaxWidth()){Column(Modifier.padding(10.dp)){
            Text(displayDate(s.time,tr("en","ar")=="ar")+" • "+if(s.source=="Manual")tr("Manual","يدوي")else tr("Background","خلفية"))
            Text(tr("Files: ${s.files} • Folders: ${s.roots}","الملفات: ${s.files} • المجلدات: ${s.roots}")+" • "+displayBytes(s.bytes,tr("en","ar")=="ar"))
            Text(tr("Duplicates: ${s.duplicateGroups} • Large: ${s.largeFiles} • Skipped: ${s.skipped}","التكرارات: ${s.duplicateGroups} • الكبيرة: ${s.largeFiles} • تعذر: ${s.skipped}"))
            Text(tr("Free device space: ","المساحة المتاحة: ")+displayBytes(s.freeBytes,tr("en","ar")=="ar"))
        }}}
        if(rows.isNotEmpty())TextButton(onClick={confirm=true}){Text(tr("Clear saved scans","مسح الفحوص المحفوظة"))}
    }
    if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text(tr("Clear scan history?","مسح سجل الفحص؟"))},confirmButton={TextButton(onClick={confirm=false;onClear()}){Text(tr("Clear","مسح"))}},dismissButton={TextButton(onClick={confirm=false}){Text(tr("Cancel","إلغاء"))}})
}
