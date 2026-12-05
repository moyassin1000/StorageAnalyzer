package com.moyassin.storageanalyzer
import android.content.Context
import java.text.DateFormat
import java.text.NumberFormat
import java.util.Date
import java.util.Locale

fun deviceArabic(ctx:Context):Boolean=ctx.resources.configuration.locales[0].language=="ar"
fun languageChoice(ctx:Context):String {
    val p=ctx.getSharedPreferences("settings",0)
    return p.getString("language",null)?:if(p.contains("arabic"))if(p.getBoolean("arabic",false))"ar" else "en" else "system"
}
fun usesArabic(ctx:Context):Boolean=when(languageChoice(ctx)){"ar"->true;"en"->false;else->deviceArabic(ctx)}
fun setLanguageChoice(ctx:Context,choice:String){
    require(choice in setOf("system","ar","en"))
    ctx.getSharedPreferences("settings",0).edit().putString("language",choice).apply()
}
fun displayBytes(n:Long,arabic:Boolean):String{
    if(!arabic)return formatBytes(n)
    val units=listOf("بايت","ك.ب","م.ب","ج.ب","ت.ب")
    var value=n.coerceAtLeast(0).toDouble();var index=0
    while(value>=1024&&index<units.lastIndex){value/=1024;index++}
    val f=NumberFormat.getNumberInstance(Locale.forLanguageTag("ar-EG")).apply{maximumFractionDigits=if(index==0)0 else 1;minimumFractionDigits=if(index==0)0 else 1;isGroupingUsed=false}
    return f.format(value)+" "+units[index]
}
fun displayDate(time:Long,arabic:Boolean):String=if(time<=0)if(arabic)"غير متاح" else "Unavailable" else DateFormat.getDateTimeInstance(DateFormat.MEDIUM,DateFormat.SHORT,if(arabic)Locale.forLanguageTag("ar-EG") else Locale.US).format(Date(time))
fun translatedCategory(kind:String,arabic:Boolean):String=if(!arabic)kind else when(kind){
    "All"->"الكل";"Images"->"الصور";"Videos"->"الفيديوهات";"Audio"->"الصوتيات";"Documents"->"المستندات";"Archives"->"الملفات المضغوطة";"APK"->"ملفات تثبيت التطبيقات";"Other"->"أخرى";"Screenshots"->"لقطات الشاشة";"Download"->"التنزيلات";"WhatsApp"->"واتساب";"Telegram"->"تيليجرام";else->kind
}
fun translatedAction(kind:String,arabic:Boolean):String=if(!arabic)kind else when(kind){
    "Scan"->"فحص";"Delete"->"حذف";"Move"->"نقل";"Copy"->"نسخ";"Image export"->"تصدير الصور";"Video export"->"تصدير الفيديوهات";"Moved to private trash"->"نقل إلى السلة المحلية";"Restore"->"استعادة";"Manual"->"يدوي";"Background"->"تلقائي";else->"عملية أخرى"
}
fun localizedError(e:Throwable,arabic:Boolean):String{
    if(!arabic)return e.message?.take(180)?: "Operation could not complete"
    if(e is SecurityException)return "لا توجد صلاحية كافية. أعد اختيار المجلد أو اسمح بالوصول من إعدادات الهاتف."
    return when(val m=e.message.orEmpty()){
        "Destination is unavailable or read-only"->"المجلد الوجهة غير متاح أو للقراءة فقط."
        "Invalid file name"->"اسم الملف غير صالح."
        "Cannot read file"->"تعذرت قراءة الملف."
        "Cannot write file"->"تعذرت كتابة الملف."
        "Extraction limit exceeded"->"تجاوز الملف الحد الآمن لفك الضغط."
        "Copy verification failed"->"فشل التحقق من سلامة النسخة."
        "Source changed; verified copy retained"->"تغير الملف الأصلي. تم الاحتفاظ بالنسخة."
        "Copy saved, source retained"->"تم حفظ النسخة ولم يُحذف الأصل."
        "Name unchanged"->"لم يتغير الاسم."
        "Provider does not support rename"->"لا يدعم هذا المجلد إعادة التسمية."
        "Name already exists"->"الاسم موجود بالفعل."
        "Cannot create folder"->"تعذر إنشاء المجلد."
        "Only ZIP extraction is supported"->"يدعم فك الضغط ملفات ZIP فقط."
        "Cannot create destination"->"تعذر إنشاء الوجهة."
        "Too many archive entries"->"عدد العناصر داخل الأرشيف كبير جدًا."
        "Invalid archive path"->"يحتوي الأرشيف على مسار غير آمن."
        "Cannot create archive folder"->"تعذر إنشاء مجلد الأرشيف."
        "Unsupported image"->"صيغة الصورة غير مدعومة."
        "Compression failed"->"فشل الضغط."
        "Not enough space for recoverable copy"->"لا توجد مساحة كافية لنسخة قابلة للاستعادة."
        "Backup verification failed"->"فشل التحقق من النسخة الاحتياطية."
        "Backup retained; provider refused deletion"->"تم الاحتفاظ بالنسخة الاحتياطية، ورفض النظام حذف الأصل."
        "Backup unavailable"->"النسخة الاحتياطية غير متاحة."
        "Restore verification failed"->"فشل التحقق من الملف المستعاد."
        "Could not remove backup"->"تعذر حذف النسخة الاحتياطية."
        "Empty export"->"الملف الناتج فارغ."
        "Output unavailable"->"تعذر الوصول إلى ملف الإخراج."
        else->when{m.startsWith("Destination already contains")->"الوجهة تحتوي على ملف بهذا الاسم.";m.startsWith("Cannot create")->"تعذر إنشاء الملف.";else->"تعذرت العملية. تحقق من الصلاحيات والمساحة ثم أعد المحاولة."}
    }
}
fun normalizeDigits(s:String):String=s.map{c->Character.digit(c,10).let{if(it>=0)('0'.code+it).toChar() else c}}.joinToString("")
