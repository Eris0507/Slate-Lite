package dev.slate

import android.content.Context

import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import okhttp3.*
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONObject
import java.io.*
import java.net.*
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private val Context.store by preferencesDataStore("preferences")
class Settings(context:Context):SettingsRepository {
    private val data=context.store
    private val speed=floatPreferencesKey("speed")
    private val height=intPreferencesKey("height")
    
    private val guide=booleanPreferencesKey("guide")
    override val prefs=data.data.map { Prefs(it[speed]?:1f,it[height]?:0,it[guide]?:true) }
    override suspend fun set(p:Prefs) {
        data.edit { it.clear(); if(p!=Prefs()){it[speed]=p.speed;it[height]=p.quality;it[guide]=p.guide} }
    }
}
private fun freshTransport()=OkHttpClient.Builder().followRedirects(false).retryOnConnectionFailure(false)
    .connectTimeout(10,TimeUnit.SECONDS).readTimeout(18,TimeUnit.SECONDS).build()
@Volatile private var transport=freshTransport()
fun renewConnections(){
    val old=transport
    transport=freshTransport()
    old.connectionPool.evictAll()
}
val http get()=transport.newBuilder()
    .addInterceptor { chain->
        val req=chain.request()
        try { trusted(req.url.toString()) } catch(e:IllegalArgumentException){throw IOException("来源受限")}
        chain.proceed(req)
    }.build()
class Status(val code:Int):IOException()
fun reason(e:Throwable)=when(e){
    is Status->when(e.code){
        401,403->"服务器拒绝访问（HTTP ${e.code}）。如果重连后仍失败，请稍后再试或在官网核对访问资格。"
        404,410->"内容不存在、已下架或链接过期"
        429->"请求过多，请稍后再试"
        in 500..599->"来源服务暂时不可用"
        else->"来源返回 HTTP ${e.code}"
    }
    is SocketTimeoutException->"请求超时"
    is UnknownHostException,is ConnectException->"无法连接，请检查网络"
    is PageProblem->e.message.orEmpty()
    is IOException->"连接失败或媒体来源受限"
    else->"数据格式或来源校验失败"
}
class JableContentSource(private val base:String):ContentRepository {
    private val ranking=RankingSession()
    @Volatile private var preview:Page?=null
    private suspend fun fetch(route:String,args:Map<String,String>):JSONObject {
        val address=trusted(base).toHttpUrl().newBuilder().addPathSegment(route)
        args.forEach { (k,v)->address.addQueryParameter(k,v) }
        return JSONObject(read(address.build()))
    }
    private suspend fun read(address:HttpUrl):String=withContext(Dispatchers.IO){



        val req=Request.Builder().url(address).cacheControl(CacheControl.FORCE_NETWORK).build()
        for(i in 0..3){
            try {
                val body=suspendCancellableCoroutine<String> { cont->
                    val call=http.newCall(req)
                    cont.invokeOnCancellation { call.cancel() }
                    call.enqueue(object:Callback {
                        override fun onFailure(call:Call,e:IOException)=cont.resumeWithException(e)
                        override fun onResponse(call:Call,response:Response) {
                            runCatching { response.use {
                                if(!it.isSuccessful) throw Status(it.code)
                                it.body!!.string()
                            } }.fold({cont.resume(it)},{cont.resumeWithException(it)})
                        }
                    })
                }
                return@withContext body
            } catch(e:IOException){
                if(!canRetry(e,i)) throw e
                delay(400L shl i)
            }
        }
        throw IOException()
    }
    override suspend fun list(filter:Filter,cursor:String)=withContext(Dispatchers.IO){
        if(base.isBlank()) {
            if(filter.section=="popular")return@withContext ranking.load(filter,cursor,::read)
            val address=WebPages.listUrl(filter,cursor)
            val html=try{read(address)}catch(e:Status){
                if(e.code==403 && filter.section=="latest" && cursor.isBlank() && filter.sort.isEmpty()){
                    preview?.let{return@withContext it}
                    val home=try{read(WebPages.listUrl(Filter("home"),""))}catch(failure:IOException){throw e}
                    WebPages.latestPreview(home)?.let{preview=it;return@withContext it}
                }
                throw e
            }
            if(filter.section=="home" && cursor.isEmpty())preview=WebPages.latestPreview(html)
            return@withContext WebPages.list(html,address,filter)
        }
        val j=fetch("list",filter.params()+if(cursor.isBlank()) emptyMap() else mapOf("cursor" to cursor))
        Page(j.films("items").distinctBy {it.id},j.optString("next"),j.strings("categories"),j.strings("sorts"),j.strings("dates"),j.strings("durations"),j.strings("qualities"))
    }
    override suspend fun detail(id:String)=withContext(Dispatchers.IO){ if(base.isBlank()) WebPages.detail(read(WebPages.video(id)),id,requireMedia=false) else parseDetail(id,fetch("detail",mapOf("id" to id))) }
}






fun playbackClient(d:Detail):OkHttpClient {
    val origin=d.stream.toHttpUrl()
    require(allowedPlaylist(origin) || (d.approved!=null && candidateDomain(origin)==d.approved))
    return transport.newBuilder().apply { if(d.approved!=null) dns(PublicMediaDns) }.addInterceptor { chain->
        val request=chain.request()
        val target=request.url
        if(!allowedTarget(target,d.approved) || request.method !in listOf("GET","HEAD"))throw IOException("媒体来源或请求类型不受支持")
        val sameSite=target.host==origin.host && (origin.host=="jable.tv" || origin.host.endsWith(".jable.tv"))
        chain.proceed(if(sameSite) request else request.newBuilder().removeHeader("Cookie")
            .removeHeader("Authorization").removeHeader("Referer").build())
    }.build()
}
fun canRetry(e:IOException,attempt:Int)=attempt<3 && when(e){is Status->e.code==408 || e.code in 500..599;is java.net.SocketTimeoutException,is java.net.SocketException,is java.io.EOFException->true;else->false}







internal object PublicMediaDns:Dns {
    override fun lookup(hostname:String)=Dns.SYSTEM.lookup(hostname).filter(::publicAddress)
        .ifEmpty { throw java.net.UnknownHostException("媒体节点没有可用公网地址") }

    fun publicAddress(ip:java.net.InetAddress):Boolean {
        if(ip.isAnyLocalAddress || ip.isLoopbackAddress || ip.isLinkLocalAddress ||
            ip.isSiteLocalAddress || ip.isMulticastAddress) return false
        val bytes=ip.address
        val a=bytes[0].toInt() and 255
        val b=bytes[1].toInt() and 255
        if(bytes.size==16)return a in 32..63 && !(a==32 && b==2)
        return a in 1..223 && !(a==100 && b in 64..127) && !(a==198 && b in 18..19)
    }
}

