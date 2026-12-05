package com.moyassin.storageanalyzer

data class CleanupGroup(val english:String,val arabic:String,val files:List<StorageFile>)

fun cleanupSuggestions(files:List<StorageFile>,now:Long):List<CleanupGroup>{
    val cutoff=now-90L*86400000
    fun old(f:StorageFile)=f.modified>0&&f.modified<cutoff
    fun inFolder(f:StorageFile,name:String)=f.path.split('/').any{it.equals(name,true)}
    return listOf(
        CleanupGroup("Application installers","ملفات تثبيت التطبيقات",files.filter{it.kind=="APK"}),
        CleanupGroup("Temporary or incomplete files","الملفات المؤقتة وغير المكتملة",files.filter{f->listOf(".tmp",".part",".crdownload",".download").any{f.name.endsWith(it,true)}}),
        CleanupGroup("Old downloads (over 90 days)","التنزيلات القديمة (أكثر من 90 يومًا)",files.filter{old(it)&&(inFolder(it,"Download")||inFolder(it,"Downloads"))}),
        CleanupGroup("Old screenshots (over 90 days)","لقطات الشاشة القديمة (أكثر من 90 يومًا)",files.filter{old(it)&&(inFolder(it,"Screenshots")||inFolder(it,"Screenshot"))}),
        CleanupGroup("Large videos (100 MB or more)","فيديوهات كبيرة (100 م.ب فأكثر)",files.filter{it.kind=="Videos"&&it.bytes>=100L*1048576}),
        CleanupGroup("Empty files (review before deleting)","ملفات فارغة (تُراجع قبل الحذف)",files.filter{it.bytes==0L})
    ).filter{it.files.isNotEmpty()}
}
