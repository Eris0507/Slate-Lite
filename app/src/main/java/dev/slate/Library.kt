package dev.slate

import android.content.Context
import android.content.ContentValues
import android.database.sqlite.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.util.concurrent.Executors

const val WEEK_MS=604800000L
enum class Shelf { HISTORY, VIDEO, ACTOR }
data class Saved(val shelf:Shelf,val film:Film,val position:Long,val updated:Long){
    fun expired(now:Long)=shelf==Shelf.HISTORY && now-updated>=WEEK_MS
    fun resume(now:Long)=if(expired(now)||finished(position,film.duration))0L else position
}
private val storage=Executors.newSingleThreadExecutor().asCoroutineDispatcher()
private val writer=CoroutineScope(SupervisorJob()+storage)
class Library private constructor(context:Context):SQLiteOpenHelper(context,"slate_local.db",null,1){
    companion object{
        private var instance:Library?=null
        @Synchronized fun get(c:Context)=instance?:Library(c.applicationContext).also{instance=it}
    }
    override fun onCreate(db:SQLiteDatabase){
        db.execSQL("CREATE TABLE saved(kind TEXT,id TEXT,title TEXT,cover TEXT,duration INTEGER,pos INTEGER,updated INTEGER,views INTEGER,hearts INTEGER,PRIMARY KEY(kind,id))")
    }
    override fun onUpgrade(db:SQLiteDatabase,old:Int,new:Int)=error("不支持的资料库版本")
    val records=MutableStateFlow<List<Saved>?>(null)
    val failure=MutableStateFlow(false)
    private var timer:Job?=null
    init { refresh() }
    private fun edit(action:SQLiteDatabase.()->Unit):Job=writer.launch{
        try{
            val db=writableDatabase
            val now=System.currentTimeMillis()
            db.beginTransaction()
            try{
                db.delete("saved","kind=? AND updated<=?",arrayOf("HISTORY",(now-WEEK_MS).toString()))
                db.action()
                db.setTransactionSuccessful()
            }finally{db.endTransaction()}
            val rows=buildList {
                db.rawQuery("SELECT kind,id,title,cover,duration,pos,updated,views,hearts FROM saved ORDER BY updated DESC",null).use{c->
                    while(c.moveToNext()){
                        val f=Film(c.getString(1),c.getString(2),c.getString(3),duration=c.getLong(4),
                            views=if(c.isNull(7))null else c.getLong(7),hearts=if(c.isNull(8))null else c.getLong(8))
                        add(Saved(Shelf.valueOf(c.getString(0)),f,c.getLong(5),c.getLong(6)))
                    }
                }
            }
            records.value=rows
            failure.value=false
            timer?.cancel()
            timer=rows.lastOrNull{it.shelf==Shelf.HISTORY}?.let{oldest->
                writer.launch{delay((oldest.updated+WEEK_MS-System.currentTimeMillis()).coerceAtLeast(1));refresh()}
            }
        }catch(e:SQLiteException){failure.value=true}
    }
    fun refresh():Job=edit{}
    fun refreshActor(info:FilmLink)=edit{
        val fields=ContentValues()
        if(info.label.isNotBlank())fields.put("title",info.label)
        if(info.avatar.isNotBlank())fields.put("cover",info.avatar)
        if(fields.size()>0)update("saved",fields,"kind=? AND id=?",arrayOf(Shelf.ACTOR.name,info.key))
    }
    fun clear(kind:Shelf?=null)=edit{
        if(kind==null)delete("saved",null,null) else delete("saved","kind=?",arrayOf(kind.name))
    }
    fun remove(kind:Shelf,id:String)=edit{delete("saved","kind=? AND id=?",arrayOf(kind.name,id))}
    fun store(kind:Shelf,f:Film,at:Long=0)=edit{
        delete("saved","kind=? AND id=?",arrayOf(kind.name,f.id))
        insertOrThrow("saved",null,ContentValues().apply{
            put("kind",kind.name);put("id",f.id);put("title",f.title);put("cover",f.cover)
            put("duration",f.duration);put("pos",at);put("updated",System.currentTimeMillis())
            put("views",f.views);put("hearts",f.hearts)
        })
    }
}


