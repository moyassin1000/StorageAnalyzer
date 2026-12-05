package com.moyassin.storageanalyzer
import android.app.*
import android.content.*
import android.os.*
import androidx.work.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.TimeUnit
import android.net.Uri

class FolderScanWorker(ctx:Context,params:WorkerParameters):CoroutineWorker(ctx,params){
    override suspend fun doWork():Result{
        val ctx=applicationContext
        val prefs=PreferenceStore(ctx).preferences.first()
        if(!prefs.periodic)return Result.success()
        val roots=prefs.roots.map(Uri::parse).filter{u->ctx.contentResolver.persistedUriPermissions.any{it.uri==u&&it.isReadPermission}}
        if(roots.isEmpty())return Result.success()
        return try{
            val result=withTimeout(7*60*1000L){ScanCoordinator.lock.withLock{Scanner(ctx).scan(roots){_,_->}}}
            val stat=StatFs(Environment.getDataDirectory().path)
            val s=ScanCoordinator.snapshot(result,"Background",roots.size,prefs.largeMb,stat.availableBytes)
            val previous=ScanDatabase.get(ctx).snapshots().last("Background")
            ScanCoordinator.save(ctx,s)
            val low=prefs.notifyLow&&stat.availableBytes<stat.totalBytes/10
            val findings=prefs.notifyFindings&&(s.largeFiles>(previous?.largeFiles?:0)||s.duplicateGroups>(previous?.duplicateGroups?:0))
            if(low||findings||prefs.notifyComplete){
                val ar=ctx.getSharedPreferences("settings",0).getBoolean("arabic",false)
                val title=if(low)if(ar)"مساحة التخزين منخفضة" else "Low storage" else if(ar)"اكتمل فحص المجلدات" else "Folder scan complete"
                notifyStorage(ctx,101,title,if(ar)"ملفات كبيرة: ${s.largeFiles} • مجموعات متكررة: ${s.duplicateGroups}" else "Large files: ${s.largeFiles} • duplicate groups: ${s.duplicateGroups}")
            };Result.success()
        }catch(e:TimeoutCancellationException){Result.success()}catch(e:CancellationException){throw e}catch(e:Exception){Result.failure()}
    }
}
fun notifyStorage(ctx:Context,id:Int,title:String,body:String){
    val nm=ctx.getSystemService(NotificationManager::class.java)
    if(!nm.areNotificationsEnabled())return
    nm.createNotificationChannel(NotificationChannel("storage","Storage reminders",NotificationManager.IMPORTANCE_DEFAULT))
    val pending=PendingIntent.getActivity(ctx,0,Intent(ctx,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    val n=Notification.Builder(ctx,"storage").setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(title).setContentText(body).setContentIntent(pending).setAutoCancel(true).build()
    try{nm.notify(id,n)}catch(_:SecurityException){}
}
fun scheduleFolderScan(ctx:Context,enabled:Boolean,hours:Long,charging:Boolean){
    val w=WorkManager.getInstance(ctx)
    if(!enabled){w.cancelUniqueWork("folder-scan");return}
    val constraints=Constraints.Builder().setRequiresBatteryNotLow(true).setRequiresCharging(charging).build()
    val req=PeriodicWorkRequestBuilder<FolderScanWorker>(hours.coerceIn(6,168),TimeUnit.HOURS).setConstraints(constraints).build()
    w.enqueueUniquePeriodicWork("folder-scan",ExistingPeriodicWorkPolicy.UPDATE,req)
}
