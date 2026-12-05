package com.moyassin.storageanalyzer

import android.content.Context
import android.net.Uri
import androidx.room.*
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private val Context.storagePreferences by preferencesDataStore(name="storage_preferences")
data class ScanPreferences(val roots:Set<String> = emptySet(),val periodic:Boolean=false,val interval:Long=24,val wifiPower:Boolean=true,val largeMb:Long=50,val notifyLow:Boolean=true,val notifyFindings:Boolean=true,val notifyComplete:Boolean=false,val theme:String="System",val accent:String="Blue",val reducedMotion:Boolean=false)
class PreferenceStore(private val ctx:Context){
    private val store=ctx.applicationContext.storagePreferences
    private object Keys{
        val roots=stringSetPreferencesKey("roots");val periodic=booleanPreferencesKey("periodic");val interval=longPreferencesKey("interval")
        val power=booleanPreferencesKey("power");val large=longPreferencesKey("large");val low=booleanPreferencesKey("low")
        val findings=booleanPreferencesKey("findings");val complete=booleanPreferencesKey("complete");val theme=stringPreferencesKey("theme")
        val accent=stringPreferencesKey("accent");val motion=booleanPreferencesKey("motion")
    }
    val preferences:Flow<ScanPreferences> = store.data.map{p->ScanPreferences(p[Keys.roots].orEmpty(),p[Keys.periodic]?:false,p[Keys.interval]?:24,p[Keys.power]?:true,p[Keys.large]?:50,p[Keys.low]?:true,p[Keys.findings]?:true,p[Keys.complete]?:false,p[Keys.theme]?:"System",p[Keys.accent]?:"Blue",p[Keys.motion]?:false)}
    suspend fun addRoot(uri:Uri){store.edit{it[Keys.roots]=it[Keys.roots].orEmpty()+uri.toString()}}
    suspend fun removeRoot(uri:String){store.edit{it[Keys.roots]=it[Keys.roots].orEmpty()-uri}}
    suspend fun schedule(enabled:Boolean,hours:Long,power:Boolean){store.edit{it[Keys.periodic]=enabled;it[Keys.interval]=hours.coerceIn(6,168);it[Keys.power]=power}}
    suspend fun notifications(low:Boolean,findings:Boolean,complete:Boolean,large:Long){store.edit{it[Keys.low]=low;it[Keys.findings]=findings;it[Keys.complete]=complete;it[Keys.large]=large.coerceIn(10,100000)}}
    suspend fun appearance(theme:String,accent:String,motion:Boolean){store.edit{it[Keys.theme]=theme;it[Keys.accent]=accent;it[Keys.motion]=motion}}
    suspend fun reset(){store.edit{p->val roots=p[Keys.roots].orEmpty();p.clear();p[Keys.roots]=roots}}
}
@Entity(tableName="scan_snapshots")
data class ScanSnapshot(@PrimaryKey(autoGenerate=true) val id:Long=0,val time:Long,val source:String,val roots:Int,val files:Int,val bytes:Long,val duplicateGroups:Int,val duplicateBytes:Long,val largeFiles:Int,val skipped:Int,val freeBytes:Long)
@Dao interface SnapshotDao{
    @Query("SELECT * FROM scan_snapshots ORDER BY time DESC LIMIT 180") fun observe():Flow<List<ScanSnapshot>>
    @Query("SELECT * FROM scan_snapshots WHERE source = :source ORDER BY time DESC LIMIT 1") suspend fun last(source:String):ScanSnapshot?
    @Insert suspend fun insert(s:ScanSnapshot)
    @Query("DELETE FROM scan_snapshots WHERE id NOT IN (SELECT id FROM scan_snapshots ORDER BY time DESC LIMIT 180)") suspend fun trim()
    @Query("DELETE FROM scan_snapshots") suspend fun clear()
}
@Database(entities=[ScanSnapshot::class],version=1,exportSchema=false)
abstract class ScanDatabase:RoomDatabase(){
    abstract fun snapshots():SnapshotDao
    companion object {
        @Volatile private var instance:ScanDatabase?=null
        fun get(ctx:Context):ScanDatabase=instance?:synchronized(this){instance?:Room.databaseBuilder(ctx.applicationContext,ScanDatabase::class.java,"scan-history.db").build().also{instance=it}}
    }
}
object ScanCoordinator{
    val lock=Mutex()
    fun snapshot(result:ScanResult,source:String,roots:Int,largeMb:Long,free:Long)=ScanSnapshot(time=System.currentTimeMillis(),source=source,roots=roots,files=result.files.size,bytes=result.files.sumOf{it.bytes},duplicateGroups=result.duplicates.size,duplicateBytes=result.duplicates.sumOf{g->g.drop(1).sumOf{it.bytes}},largeFiles=result.files.count{it.bytes>=largeMb*1024*1024},skipped=result.skipped,freeBytes=free)
    suspend fun save(ctx:Context,s:ScanSnapshot){val dao=ScanDatabase.get(ctx).snapshots();dao.insert(s);dao.trim()}
}
