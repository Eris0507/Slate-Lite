package dev.slate

import org.json.JSONObject
import okhttp3.HttpUrl.Companion.toHttpUrl
import kotlinx.coroutines.flow.Flow

data class Film(val id:String,val title:String,val cover:String="",val description:String="",
    val category:String="",val duration:Long=0,val views:Long?=null,val hearts:Long?=null,val tags:Set<String> = emptySet())
data class Page(val items:List<Film>,val next:String="",val categories:List<String> = emptyList(),
    val sorts:List<String> = emptyList(),val dates:List<String> = emptyList(),val lengths:List<String> = emptyList(),val qualities:List<String> = emptyList(),val names:Map<String,String> = emptyMap(),val notice:String="",val countText:String="",val actor:FilmLink?=null)
data class Detail(val film:Film,val related:List<Film>,val stream:String,val mime:String?,val headers:Map<String,String>,val issue:String="",val links:List<FilmLink> = emptyList(),val published:String="",val pending:okhttp3.HttpUrl?=null,val approved:String?=null)
data class FilmLink(val type:String,val key:String,val label:String,val avatar:String="")
data class Filter(val section:String,val query:String="",val category:String="",val sort:String="",val date:String=if(section=="popular")"week" else "",val length:String="",val resolution:String="",val tag:String="") {
    fun params()=mapOf("section" to section,"q" to query.trim(),"category" to category,"tag" to tag,"sort" to sort,"date" to date,"duration" to length,"quality" to resolution).filterValues { it.isNotEmpty() }
}
interface ContentRepository {
    suspend fun list(filter:Filter,cursor:String):Page
    suspend fun detail(id:String):Detail
}
data class Prefs(val speed:Float=1f,val quality:Int=0,val guide:Boolean=true)
interface SettingsRepository {
    val prefs:Flow<Prefs>
    suspend fun set(p:Prefs)
}
fun trusted(url:String):String {
    val u=url.toHttpUrl()
    require(u.isHttps && u.port==443 && u.username.isEmpty() && u.password.isEmpty() &&
        (u.host=="jable.tv" || u.host.endsWith(".jable.tv"))) { "来源未经授权" }
    return url
}
fun JSONObject.strings(k:String)=optJSONArray(k)?.let { a-> List(a.length()){a.getString(it)} } ?: emptyList()
fun JSONObject.film()=Film(getString("id").also { require(it.matches(Regex("[a-zA-Z0-9_.-]{1,160}"))) },
    getString("title").also {require(it.isNotBlank())},optString("cover").also { if(it.isNotEmpty()) trusted(it) },
    optString("description"),optString("category"),optLong("durationMs"))
fun JSONObject.films(k:String)=getJSONArray(k).let { a->List(a.length()){a.getJSONObject(it).film()} }
fun parseDetail(id:String,j:JSONObject):Detail {
    val f=j.film()
    require(f.id==id) { "详情 ID 与选择不一致" }
    val m=j.getJSONObject("media")
    require(m.getString("id")==id) { "媒体 ID 与详情不一致" }
    val h=m.optJSONObject("headers")
    val headers=listOf("Referer","User-Agent","Cookie").mapNotNull { k->
        h?.optString(k)?.takeIf { it.isNotEmpty() }?.let { if(k=="Referer") trusted(it); k to it }
    }.toMap()
    return Detail(f,if(j.has("related")) j.films("related") else emptyList(),trusted(m.getString("url")),
        m.optString("mime").ifBlank { null },headers)
}
fun jump(pos:Long,right:Boolean,total:Long)=(pos+if(right) 5000 else -5000).coerceIn(0L,if(total>0) total else Long.MAX_VALUE)
fun finished(pos:Long,total:Long)=total>0 && pos>=total-minOf(15000L,total/20)
fun gestureSpeed(hold:Float?)=hold?:1f
fun quality(request:Int,available:List<Int>)=request.takeIf { it in available } ?: 0
fun clock(ms:Long):String {
    val s=ms.coerceAtLeast(0)/1000
    return "%d:%02d:%02d".format(s/3600,s/60%60,s%60)
}




private val providers=setOf("jable.tv","mushroomtrack.com","cdnlab.live")
private val streamingNode=Regex("[a-z]{5}-[a-z]{5}[.]alonestreaming[.]com")
fun mediaHost(host:String)=streamingNode.matches(host) || providers.any {host==it || host.endsWith(".$it")}
fun secureMedia(url:okhttp3.HttpUrl)=url.isHttps && url.port==443 &&
    url.username.isEmpty() && url.password.isEmpty()

fun candidateDomain(url:okhttp3.HttpUrl):String? {
    if(!secureMedia(url) || !url.encodedPath.endsWith(".m3u8",true) ||
        !url.host.matches(Regex("[a-z0-9.-]+[.][a-z]{2,63}"))) return null
    return url.topPrivateDomain()?.takeUnless { it.substringAfterLast('.') in setOf("local","internal","localhost","home","lan","arpa","onion") }
}

fun Detail.authorize(domains:Set<String>):Detail {
    val url=pending ?: return this
    val root=candidateDomain(url)?.takeIf { it in domains } ?: return this
    return copy(stream=url.toString(),mime="application/x-mpegURL",issue="",pending=null,approved=root)
}

fun allowedTarget(url:okhttp3.HttpUrl,approved:String?=null)=secureMedia(url) &&
    (mediaHost(url.host) || (approved!=null && url.topPrivateDomain()==approved))
fun allowedPlaylist(url:okhttp3.HttpUrl)=allowedTarget(url) &&
    (url.encodedPath.endsWith(".m3u8",true) || runCatching{trusted(url.toString())}.isSuccess)






fun appendPage(previous:Page,incoming:Page,cursor:String):Page{
    val merged=(previous.items+incoming.items).distinctBy{it.id}
    val more=merged.size>previous.items.size && incoming.next!=cursor
    return previous.copy(items=merged,next=if(more)incoming.next else "")
}




