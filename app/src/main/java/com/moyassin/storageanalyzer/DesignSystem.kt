package com.moyassin.storageanalyzer

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

data class ToolShortcut(val title:String,val description:String,val icon:ImageVector,val tint:Color,val enabled:Boolean=true,val click:()->Unit)

@Composable fun SectionHeading(title:String,description:String?=null){
    Column(verticalArrangement=Arrangement.spacedBy(3.dp)){
        Text(title,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
        if(description!=null)Text(description,color=MaterialTheme.colorScheme.onSurfaceVariant,style=MaterialTheme.typography.bodySmall)
    }
}
@Composable fun ToolGrid(shortcuts:List<ToolShortcut>){
    Column(verticalArrangement=Arrangement.spacedBy(10.dp)){
        shortcuts.chunked(2).forEach{pair->
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){
                pair.forEach{tool->ToolTile(tool,Modifier.weight(1f))}
                if(pair.size==1)Spacer(Modifier.weight(1f))
            }
        }
    }
}
@Composable private fun ToolTile(tool:ToolShortcut,modifier:Modifier){
    Card(modifier.fillMaxWidth().heightIn(min=136.dp).clickable(enabled=tool.enabled,onClick=tool.click),
        shape=RoundedCornerShape(20.dp),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surfaceContainerLow),
        border=BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant)){
        Column(Modifier.padding(13.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Box(Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(listOf(tool.tint,tool.tint.copy(alpha=.72f)))),contentAlignment=Alignment.Center){Icon(tool.icon,null,tint=Color.White,modifier=Modifier.size(25.dp))}
                Spacer(Modifier.weight(1f));Icon(Icons.Default.ChevronRight,null,tint=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.size(18.dp))
            }
            Text(tool.title,fontWeight=FontWeight.SemiBold,style=MaterialTheme.typography.titleSmall,color=if(tool.enabled)MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
            Text(tool.description,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=2)
        }
    }
}
@Composable fun GuidedHome(files:List<StorageFile>,duplicates:List<List<StorageFile>>,scanned:Boolean,available:Boolean,used:Float,ar:Boolean,tr:(String,String)->String,onLarge:()->Unit,onDuplicates:()->Unit,onCleanup:()->Unit,onMedia:()->Unit,onFiles:()->Unit,onCompress:()->Unit,onApps:()->Unit,onReports:()->Unit,onTrash:()->Unit,onGuide:()->Unit){
    val candidates=remember(files){cleanupSuggestions(files,System.currentTimeMillis()).flatMap{it.files}.distinctBy{it.uri}}
    val duplicateBytes=duplicates.sumOf{g->g.drop(1).sumOf{it.bytes}}
    val large=files.count{it.bytes>=100L*1048576}
    Column(verticalArrangement=Arrangement.spacedBy(14.dp)){
        SectionHeading(tr("Storage assistant","مساعد التخزين"),tr("Practical suggestions, never automatic deletion.","اقتراحات عملية دون حذف تلقائي."))
        Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.primaryContainer),shape=RoundedCornerShape(20.dp)){
            Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment=Alignment.CenterVertically){
                Icon(if(used>=.9f)Icons.Default.Warning else Icons.Default.TipsAndUpdates,null,tint=MaterialTheme.colorScheme.onPrimaryContainer,modifier=Modifier.size(30.dp));Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)){
                    Text(if(used>=.9f)tr("Storage is nearly full","مساحة التخزين شبه ممتلئة")else if(!scanned)tr("Start with a folder scan","ابدأ بفحص مجلد")else if(duplicateBytes>0)tr("Review identical copies first","راجع النسخ المتطابقة أولًا")else tr("Review large and old files","راجع الملفات الكبيرة والقديمة"),fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(if(!scanned)tr("Select a folder or analyze accessible media.","اختر مجلدًا أو حلّل الوسائط المسموح بها.")else tr("Verified duplicates: ","مساحة التكرار المؤكد: ")+displayBytes(duplicateBytes,ar),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
        }
        SectionHeading(tr("Quick tools","الأدوات السريعة"))
        ToolGrid(listOf(
            ToolShortcut(tr("Large files","الملفات الكبيرة"),if(scanned)tr("$large files over 100 MB","$large ملف بحجم 100 م.ب فأكثر")else tr("Find space usage","معرفة الملفات الأكبر"),Icons.Default.InsertDriveFile,Color(0xFF2563EB),available,onLarge),
            ToolShortcut(tr("Duplicates","الملفات المكررة"),if(scanned)displayBytes(duplicateBytes,ar)else tr("Exact copies","النسخ المتطابقة"),Icons.Default.ContentCopy,Color(0xFF7C3AED),available,onDuplicates),
            ToolShortcut(tr("Smart cleanup","تنظيف ذكي"),if(scanned)tr("${candidates.size} suggestions"," ${candidates.size} اقتراح")else tr("Review candidates","مراجعة المقترحات"),Icons.Default.CleaningServices,Color(0xFF059669),available,onCleanup),
            ToolShortcut(tr("Device media","وسائط الجهاز"),tr("Images, audio, video","الصور والصوت والفيديو"),Icons.Default.PermMedia,Color(0xFF0891B2),available,onMedia),
            ToolShortcut(tr("File manager","مدير الملفات"),tr("Search, sort, manage","بحث وفرز وإدارة"),Icons.Default.Folder,Color(0xFFCA8A04),available,onFiles),
            ToolShortcut(tr("Compress media","ضغط الوسائط"),tr("Save a new copy","حفظ نسخة جديدة"),Icons.Default.Compress,Color(0xFFEA580C),available,onCompress),
            ToolShortcut(tr("Applications","التطبيقات"),tr("Review storage use","مراجعة المساحة"),Icons.Default.Apps,Color(0xFF4F46E5),available,onApps),
            ToolShortcut(tr("Reports","التقارير"),tr("History and export","السجل والتصدير"),Icons.Default.Assessment,Color(0xFF0D9488),available,onReports),
            ToolShortcut(tr("Trash","المحذوفات"),tr("Restore backups","استعادة النسخ"),Icons.Default.RestoreFromTrash,Color(0xFF64748B),available,onTrash),
            ToolShortcut(tr("Help center","مركز المساعدة"),tr("Permissions & tips","الصلاحيات والنصائح"),Icons.Default.HelpOutline,Color(0xFF334155),available,onGuide)
        ))
    }
}

@Composable fun HelpCenter(tr:(String,String)->String,onClose:()->Unit){
    val topics=listOf(
        Triple(tr("Getting started","بدء الاستخدام"),tr("Choose a folder, then scan. Add more folders and use Scan all saved to review them together.","اختر مجلدًا ثم افحصه. أضف مجلدات أخرى واضغط فحص الكل لمراجعتها معًا."),Icons.Default.FolderOpen),
        Triple(tr("Why some files are missing","لماذا لا تظهر بعض الملفات؟"),tr("Android restricts private folders and some storage roots. Device media access may be partial. Grant only the access you need.","يقيّد أندرويد المجلدات الخاصة وبعض المسارات الرئيسية. قد تكون صلاحية الوسائط جزئية. امنح الوصول اللازم فقط."),Icons.Default.Security),
        Triple(tr("Safe cleanup","التنظيف الآمن"),tr("Review filenames, previews and sizes. Keep at least one duplicate. Private backups still use space; Android trash may not free it immediately.","راجع الأسماء والمعاينات والأحجام. احتفظ بنسخة من المتطابقات. النسخ الاحتياطية تشغل مساحة وقد لا تحرر سلة النظام المساحة فورًا."),Icons.Default.VerifiedUser),
        Triple(tr("Image and video compression","ضغط الصور والفيديو"),tr("Select media first, choose quality and destination. Originals are kept; output size depends on content and codec.","حدد الوسائط ثم الجودة والوجهة. يحتفظ التطبيق بالأصول؛ الحجم الناتج يعتمد على المحتوى والترميز."),Icons.Default.Image),
        Triple(tr("Scheduled scans","الفحص الدوري"),tr("Enable saved-folder scans in Settings. Android schedules the time and may limit background work; no files are deleted automatically.","فعّل فحص المجلدات المحفوظة في الإعدادات. يحدد أندرويد الوقت وقد يقيّد العمل في الخلفية؛ لا حذف تلقائيًا."),Icons.Default.Schedule),
        Triple(tr("Advertisements and privacy","الإعلانات والخصوصية"),tr("No ads during deletion or active scans. Essential features remain available without watching an optional reward ad.","لا إعلانات أثناء الحذف أو الفحص النشط. تبقى الأدوات الأساسية متاحة دون مشاهدة إعلان المكافأة الاختياري."),Icons.Default.PrivacyTip)
    )
    AlertDialog(onDismissRequest=onClose,title={Text(tr("Help center","مركز المساعدة"))},text={
        androidx.compose.foundation.lazy.LazyColumn(Modifier.heightIn(max=470.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
            items(topics.size){i->val(t,d,icon)=topics[i];Row(verticalAlignment=Alignment.Top){Icon(icon,null,tint=MaterialTheme.colorScheme.primary);Spacer(Modifier.width(10.dp));Column{Text(t,fontWeight=FontWeight.Bold);Text(d,style=MaterialTheme.typography.bodyMedium)}}}
        }
    },confirmButton={TextButton(onClick=onClose){Text(tr("Done","تم"))}})
}
@Composable fun ToolMenu(mode:String,tr:(String,String)->String,onMode:(String)->Unit){
    val entries=listOf(
        Triple("Review",tr("Smart review","مراجعة ذكية"),Icons.Default.AutoAwesome),
        Triple("Folders",tr("Folders","المجلدات"),Icons.Default.Folder),
        Triple("Files",tr("File tools","أدوات الملفات"),Icons.Default.FolderCopy),
        Triple("Media",tr("Compression","الضغط"),Icons.Default.Compress),
        Triple("Apps",tr("Applications","التطبيقات"),Icons.Default.Apps),
        Triple("Trash",tr("Trash","المحذوفات"),Icons.Default.RestoreFromTrash),
        Triple("Reports",tr("Reports","التقارير"),Icons.Default.Assessment)
    )
    var expanded by remember{mutableStateOf(false)}
    Box(Modifier.fillMaxWidth()){
        OutlinedButton(onClick={expanded=true},modifier=Modifier.fillMaxWidth().heightIn(min=52.dp),shape=RoundedCornerShape(16.dp)){
            val current=entries.firstOrNull{it.first==mode}?:entries.first()
            Icon(current.third,null);Spacer(Modifier.width(10.dp));Text(current.second,Modifier.weight(1f));Icon(Icons.Default.ExpandMore,null)
        }
        DropdownMenu(expanded=expanded,onDismissRequest={expanded=false}){
            entries.forEach{(k,title,icon)->DropdownMenuItem(text={Text(title)},leadingIcon={Icon(icon,null)},trailingIcon={if(k==mode)Icon(Icons.Default.Check,null)else Spacer(Modifier.width(18.dp))},onClick={onMode(k);expanded=false})}
        }
    }
}
