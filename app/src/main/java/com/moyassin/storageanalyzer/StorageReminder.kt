package com.moyassin.storageanalyzer
import android.app.*
import android.content.*
import android.os.*
import androidx.work.*
import java.util.concurrent.TimeUnit
class StorageReminder(context:Context,params:WorkerParameters):Worker(context,params){
    override fun doWork():Result{
        val ctx=applicationContext
        if(!ctx.getSharedPreferences("settings",0).getBoolean("reminder",false))return Result.success()
        val stat=StatFs(Environment.getDataDirectory().path)
        val low=stat.availableBytes < stat.totalBytes/10
        val nm=ctx.getSystemService(NotificationManager::class.java)
        if(!nm.areNotificationsEnabled())return Result.success()
        val ar=ctx.getSharedPreferences("settings",0).getBoolean("arabic",false)
        nm.createNotificationChannel(NotificationChannel("storage","Storage reminders",NotificationManager.IMPORTANCE_DEFAULT))
        val pending=PendingIntent.getActivity(ctx,0,Intent(ctx,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val title=if(low)if(ar)"مساحة الهاتف منخفضة" else "Low storage" else if(ar)"تذكير بفحص المساحة" else "Storage review reminder"
        val n=Notification.Builder(ctx,"storage").setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(title).setContentText((if(ar)"المساحة المتاحة: " else "Available: ")+formatBytes(stat.availableBytes)).setContentIntent(pending).setAutoCancel(true).build()
        try{nm.notify(100,n)}catch(_:SecurityException){}
        return Result.success()
    }
}
fun scheduleReminder(ctx:Context,enabled:Boolean){
    val w=WorkManager.getInstance(ctx)
    if(enabled)w.enqueueUniquePeriodicWork("storage-review",ExistingPeriodicWorkPolicy.UPDATE,PeriodicWorkRequestBuilder<StorageReminder>(1,TimeUnit.DAYS).build())
    else w.cancelUniqueWork("storage-review")
}
