package dev.slate

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

class PageProblem(message:String):Exception(message)

object WebPages {
    private const val root="https://jable.tv"
    private val slug=Regex("[a-z0-9_-]{1,160}")
    private val sorts=mapOf("近期最佳" to "post_date_and_popularity","最近更新" to "post_date",
        "最多观看" to "video_viewed","最多收藏" to "most_favourited")
    private fun pathId(url:String,type:String):String? {
        val u=runCatching {url.toHttpUrl()}.getOrNull() ?: return null
        val id=u.pathSegments.getOrNull(1) ?: return null
        return id.takeIf {slug.matches(it) && u.newBuilder().query(null).fragment(null).build().toString()=="$root/$type/$id/"}
    }
    fun video(id:String):HttpUrl {
        require(slug.matches(id))
        return "$root/videos/$id/".toHttpUrl()
    }
    fun listUrl(f:Filter,cursor:String):HttpUrl {
        val path=when(f.section){
            "home"->"/"
            "latest"->"/latest-updates/"
            "popular"->"/hot/"
            "search"->if(f.query.isBlank()) "/" else "/search/"
            "linked_tags","models","linked_categories"->"/"+f.section.removePrefix("linked_")+"/"+f.tag.also{require(linkKey.matches(it))}+"/"
            "tags"->"/tags/"+f.tag.also{require(it in tagNames)}+"/"
            "categories"->if(f.category.isBlank()) "/categories/" else "/categories/"+f.category.also{require(slug.matches(it))}+"/"
            else->throw PageProblem("栏目不可用")
        }
        val b=(root+path).toHttpUrl().newBuilder()
        if(path=="/search/") b.addQueryParameter("q",f.query.trim())
        if(f.section=="popular"){
            require(f.date in hotRanges)
            if(f.date!="week") b.addQueryParameter("sort_by",rankSort.getValue(f.date))
        }else sorts[if(f.section=="models" && f.sort=="最高收藏")"最多收藏" else f.sort]?.let {b.addQueryParameter("sort_by",it)}
        if(cursor.isNotEmpty()) b.addQueryParameter("from",cursor.toInt().also{require(it>1)}.toString())
        return b.build()
    }
    internal fun document(html:String,url:HttpUrl):Document {
        val doc=Jsoup.parse(html,url.toString())
        if(doc.title().contains("Just a moment",true) || doc.selectFirst("#challenge-form, .cf-turnstile, input[type=password]")!=null)
            throw PageProblem("网站要求验证或登录，已停止读取")
        return doc
    }
    private fun cover(url:String)=runCatching{trusted(url)}.getOrDefault("")
    private fun duration(text:String):Long {
        if(!Regex("""(?:\d+:)?\d{1,2}:[0-5]\d""").matches(text))return 0
        return text.split(':').fold(0L){n,t->n*60+(t.toLongOrNull()?:return 0)}*1000
    }
    private fun cards(area:Element)=area.select("div.video-img-box").mapNotNull { card->
        if(card.select(".ribbon-top-left").any{Regex("會員|会员|member",RegexOption.IGNORE_CASE).containsMatchIn(it.text())})return@mapNotNull null
        val link=card.selectFirst("div.detail h6 a[href]") ?: return@mapNotNull null
        val id=pathId(link.absUrl("href"),"videos") ?: return@mapNotNull null
        val title=link.text().trim().ifEmpty{return@mapNotNull null}
        val img=card.selectFirst("img")
        val thumb=img?.absUrl("data-src").orEmpty().ifEmpty {img?.absUrl("src").orEmpty()}
        val stats=cardStats(card)
        Film(id,title,cover(thumb),duration=duration(card.selectFirst("span.label")?.text().orEmpty()),views=stats.first,hearts=stats.second,
            tags=card.select("a[href]").mapNotNull{pathId(it.absUrl("href"),"tags")}.toSet())
    }.distinctBy{it.id}

    fun list(html:String,url:HttpUrl,f:Filter):Page {
        return parseList(document(html,url),url,f)
    }
    internal fun parseList(doc:Document,url:HttpUrl,f:Filter):Page{
        val area=doc.selectFirst("div[id^=list_videos]")?:doc.getElementById("site-content")?:doc
        val items=cards(if(f.section=="home")doc else area)
        fun options(type:String)=doc.select("a[href]").mapNotNull{pathId(it.absUrl("href"),type)}.distinct()
        val names=categoryNames(doc)
        val cats=if(f.section=="categories") (options("categories")+f.category).filter{it.isNotBlank()}.distinct() else emptyList()
        if(items.isEmpty() && cats.isEmpty() && doc.selectFirst(".empty-content, .no-results, .empty, div[id^=list_videos]")==null)
            throw PageProblem("未识别到影片列表，网页结构可能已变化")
        val next=(url.queryParameter("from")?.toIntOrNull()?:1)+1
        val pager=doc.select(".pagination a, a[rel=next], .pagination [data-parameters], [data-parameters*=from:], [data-parameters*=from=], .pagination [data-page]")
        val more=pager.any{el->
            val href=runCatching{el.absUrl("href").toHttpUrl()}.getOrNull()
            val same=href!=null && href.host==url.host && href.encodedPath==url.encodedPath
            val param=Regex("""(?:^|[;,&\s])from\s*[:=]\s*(\d+)""").find(el.attr("data-parameters"))?.groupValues?.get(1)?.toIntOrNull()
            val target=param?:el.attr("data-page").toIntOrNull()?:href?.queryParameter("from")?.toIntOrNull()
            (param!=null || el.hasAttr("data-page") || same || el.attr("href").isBlank() || el.attr("href").startsWith("#")) &&
                (target==next || (target==null && el.text().toIntOrNull()==next))
        } || (items.size>=12 && f.section !in setOf("home","latest") && pager.none{it.hasAttr("data-parameters") || it.hasAttr("data-page") || it.attr("href").contains("from=")})
        val available=sorts.filterValues{v->doc.select("a[href], [data-parameters]").any{
            it.attr("href").contains("sort_by=$v") || it.attr("data-parameters").contains("sort_by:$v")
        }}.keys.toList()
        val count=if(f.section=="popular") Regex("""([0-9][0-9,]*)\s*部影片""").find(doc.text())?.groupValues?.get(1).orEmpty() else ""
        return Page(items,if(more)next.toString() else "",cats,available,names=names,countText=count,
            actor=if(f.section=="models") profile(doc,f.tag) else null)
    }
    private val translations=mapOf("bdsm" to "捆绑调教","sex-only" to "纯性爱","chinese-subtitle" to "中文字幕","insult" to "羞辱","uniform" to "制服","roleplay" to "角色扮演","private-cam" to "私密自拍","uncensored" to "无码","pov" to "主观视角","groupsex" to "多人","pantyhose" to "丝袜","lesbian" to "女同性恋")
    private fun categoryNames(doc:Document):Map<String,String>{
        val result=mutableMapOf<String,String>()
        for(a in doc.select("a[href]")){
            val key=pathId(a.absUrl("href"),"categories")?:continue
            val name=listOf(a.selectFirst("h6,h5,h4,.title")?.text().orEmpty(),a.attr("title"),a.text(),a.selectFirst("img")?.attr("alt").orEmpty())
                .map{it.replace(Regex("""[\d,]+\s*(部影片|部视频|部視頻|videos?)""",RegexOption.IGNORE_CASE),"").trim()}
                .firstOrNull { it.length in 1..40 && it.any{c->c.code in 0x3400..0x9fff} }
            if(name!=null)result[key]=name else result.putIfAbsent(key,translations[key]?:key.replace("-"," "))
        }
        return result
    }
    fun latestPreview(html:String):Page?{
        val doc=document(html,listUrl(Filter("home"),""))
        val heading=doc.select("h1,h2,h3,h4,h5,h6").firstOrNull { Regex("^(最近更新|最新更新|最新影片|最新视频|最新視頻|Latest Updates)",RegexOption.IGNORE_CASE).containsMatchIn(it.text()) }?:return null
        val section=heading.parents().firstOrNull{it.tagName()!="body" && it.tagName()!="html" && it.selectFirst("div.video-img-box")!=null}?:return null
        if(section.select("h1,h2,h3,h4,h5").any{it!=heading && it.text().contains("熱門")})return null
        return cards(section).takeIf{it.isNotEmpty()}?.let{ Page(it,notice="首页 · 最近更新预览。完整列表暂时不可用。") }
    }
    private val assignment=Regex("""(?:\b(?:hls_?url|video_?url|m3u8_?url)\b["']?\s*[:=]|\bhls\w*\.loadSource\s*\()\s*["']([^"']+)["']""",RegexOption.IGNORE_CASE)
    fun detail(html:String,id:String,requireMedia:Boolean=true):Detail {
        val url=video(id)
        val doc=document(html,url)
        fun meta(name:String)=doc.selectFirst("meta[property=$name]")?.attr("content").orEmpty()
        listOf(meta("og:url"),doc.selectFirst("link[rel=canonical]")?.absUrl("href").orEmpty())
            .filter{it.isNotBlank()}.forEach {if(pathId(it,"videos")!=id)throw PageProblem("详情页与所选影片不一致")}
        val title=meta("og:title").ifBlank{doc.selectFirst("h1")?.text().orEmpty()}
        if(title.isBlank())throw PageProblem("详情标题缺失")
        val links=doc.select("video, video source").flatMap { el->
            listOf("src","data-src","data-hls").mapNotNull{el.attr(it).takeIf(String::isNotBlank)}
        }+doc.select("script:not([src])").flatMap{script->assignment.findAll(script.data()).map{
            it.groupValues[1].replace("\\/","/").replace("\\u0026","&",true).replace("\\u002F","/",true)
        }.toList()}
        val streams=links.mapNotNull{url.resolve(it)}.filter{it.encodedPath.endsWith(".m3u8",true)}.distinct()
        val stream=streams.singleOrNull()
        val media=stream?.takeIf(::allowedPlaylist)?.toString().orEmpty()
        val issue=when {
            media.isNotEmpty()->""
            streams.size>1->"P03 · 找到 "+streams.size+" 个不同的播放清单，无法确认哪一个属于当前影片。"
            stream!=null && !stream.isHttps->"P04 · 播放地址未使用 HTTPS，已停止连接。"
            stream!=null && !mediaHost(stream.host)->
                "P05 · 播放清单位于 "+stream.host+"，该域名不在应用允许的范围内。"
            stream!=null->"P06 · 播放地址包含不允许的端口或身份信息。"
            links.isNotEmpty()->"P02 · 已找到播放器字段，但未识别出 HLS 播放清单。"
            else->"P01 · 详情页已加载，未识别到播放器地址字段。"
        }
        if(requireMedia && issue.isNotEmpty()) throw PageProblem(issue)
        val film=Film(id,title,cover(meta("og:image")),meta("og:description"))
        val info=metadata(doc)
        return Detail(film,cards(doc).filterNot{it.id==id},media,if(media.isEmpty())null else "application/x-mpegURL",emptyMap(),issue,info.first,info.second,stream?.takeIf { media.isEmpty() && candidateDomain(it)!=null })
    }

    private val linkKey=Regex("""[\p{L}\p{N}_-]{1,160}""")
    private val relative=Regex("""(?:\d+\s*(?:秒鐘?|分钟|分鐘|小時|小时|天|日|週|周|星期|個月|个月|月|年)\s*(?:以)?前|剛剛|刚刚|昨天|\d+\s+(?:seconds?|minutes?|hours?|days?|weeks?|months?|years?)\s+ago)""",RegexOption.IGNORE_CASE)
    private fun actorText(a:Element):String{
        val names=a.getAllElements().flatMap{e->
            listOf("data-original-title","data-bs-original-title","data-bs-title","title","alt","aria-label","data-name").map{e.attr(it)}
        }+a.text()
        return names.map{it.trim()}.filter{it.length in 1..64 && it.lowercase() !in setOf("avatar","model","头像","頭像")}
            .let{values->values.firstOrNull{it.length>1}?:values.firstOrNull().orEmpty()}
    }
    private fun portrait(area:Element):String{
        val nodes=area.getAllElements()
        for(attr in listOf("data-src","data-original","data-lazy-src","data-background-image","data-background","data-bg","data-avatar","data-srcset","srcset","style","src")){
            for(el in nodes){
                val raw=el.attr(attr).trim()
                if(raw.isBlank()) continue
                val path=when(attr){
                    "style"->Regex("""url\(\s*["'']?([^"'')]+)""",RegexOption.IGNORE_CASE).find(raw)?.groupValues?.get(1)
                    "srcset","data-srcset"->raw.substringBefore(",").trim().substringBefore(" ")
                    else->raw
                }?:continue
                val resolved=el.baseUri().toHttpUrl().resolve(path.trim())?:continue
                val url=cover(resolved.toString())
                if(url.isNotEmpty() && !resolved.encodedPath.contains("placeholder",true))return url
            }
        }
        return ""
    }
    private fun profile(doc:Document,key:String):FilmLink?{
        val canonical=doc.selectFirst("link[rel=canonical]")?.absUrl("href").orEmpty()
        if(canonical.isNotEmpty() && trusted(canonical).toHttpUrl().pathSegments.filter{it.isNotBlank()}!=listOf("models",key))
            throw PageProblem("演员主页与所选人物不一致")
        val head=doc.selectFirst(".model-info,.model-detail,.model-profile,.profile-header,.model-header,[itemtype$=/Person]")
        val heading=head?.selectFirst("h1,h2,.name,[itemprop=name]")?:doc.selectFirst(".model-name,#site-content h1,main h1,h1")
        val name=heading?.clone()?.apply{select("small,.badge,.count,button,.avatar").remove()}?.text()?.trim().orEmpty()
        val avatar=doc.select(".model-avatar,.model-img,.model-cover,.avatar,.profile-avatar,.model-photo,[itemprop=image],img[src*=/models/],img[data-src*=/models/]")
            .firstOrNull{it.closest(".video-img-box,nav,footer,.comments,.comment,aside,.user-menu")==null &&
                (it.closest("a[href*=/models/]")?.absUrl("href")?.let{u->u.trimEnd('/').endsWith("/models/$key")}!=false)}
        val image=avatar?.let{portrait(it)}.orEmpty().ifBlank{head?.let{portrait(it)}.orEmpty()}
            .ifBlank{doc.selectFirst("meta[property=og:image]")?.absUrl("content")?.takeIf{it.contains("/models/") }?.let{cover(it)}.orEmpty()}
        val meta=doc.selectFirst("meta[property=og:title]")?.attr("content").orEmpty().substringBefore(" - Jable").trim()
        val label=listOf(name,avatar?.let{actorText(it)}.orEmpty(),meta).firstOrNull{it.length in 2..64 && !it.contains("Jable",true) && !it.contains("部影片") && it !in listOf("女优","女優","所有影片","最新影片","熱門影片")}.orEmpty()
        if(image.isEmpty() && label.isEmpty())return null
        return FilmLink("models",key,label,image)
    }
    private fun metadata(doc:Document):Pair<List<FilmLink>,String>{
        val area=(doc.getElementById("site-content")?:doc.body()).clone()
        area.select("nav,header nav,footer,aside,.video-img-box,.comments,#comments,.comment,.comment-item,[id^=list_videos],.related-videos,script,style").remove()
        val links=area.select("a[href]").mapNotNull { a->
            val u=runCatching{trusted(a.absUrl("href")).toHttpUrl()}.getOrNull()?:return@mapNotNull null
            val parts=u.pathSegments.dropLastWhile{it.isEmpty()}
            if(parts.size!=2 || u.host!="jable.tv" || !linkKey.matches(parts[1]))return@mapNotNull null
            val (type,key)=parts
            if(type !in setOf("tags","categories","models"))return@mapNotNull null
            val img=a.selectFirst("img,[data-src],[style*=background-image]")
            val label=listOf(a.attr("data-original-title"),a.attr("data-bs-original-title"),a.attr("title"),
                img?.attr("alt").orEmpty(),img?.attr("title").orEmpty(),a.text(),a.attr("aria-label"),tagNames[key].orEmpty(),key.replace("-"," "))
                .map{it.trim().trimStart('#','/').trim()}.first{it.isNotBlank()}.take(64)
            if(type=="models")return@mapNotNull FilmLink(type,key,actorText(a).ifBlank{label},portrait(a))
            FilmLink(type,key,label)

        }.distinctBy{it.type to it.key}
        val stamp=doc.selectFirst("meta[itemprop=uploadDate],meta[property=article:published_time],meta[itemprop=datePublished]")?.attr("content")
            ?:area.selectFirst("time[datetime]")?.attr("datetime")
        val age=stamp?.let{publishedAge(it)}?:relative.find(area.text())?.value.orEmpty()
        return links to age
    }
}

fun publishedAge(raw:String,now:java.time.Instant=java.time.Instant.now()):String?{
    val start=runCatching{java.time.Instant.parse(raw)}.getOrNull()
        ?:runCatching{java.time.LocalDate.parse(raw).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant()}.getOrNull()?:return null
    val seconds=now.epochSecond-start.epochSecond
    if(seconds<0)return null
    for((unit,label) in listOf(31536000 to "年",2592000 to "个月",604800 to "周",86400 to "天",3600 to "小时",60 to "分钟")){
        if(seconds>=unit)return (seconds/unit).toString()+label+"前"
    }
    return "刚刚"
}




private val counterPattern=Regex("""(?:[0-9]{1,3}(?:[ ,，\u00a0\u202f][0-9]{3})+|[0-9]+)""")
private fun counter(raw:String):Long?=raw.trim().takeIf{counterPattern.matches(it)}?.filter{it.isDigit()}?.toLongOrNull()

internal fun cardStats(card:Element):Pair<Long?,Long?>{
    val info=card.selectFirst(".detail")?:return null to null
    var views=counter(info.selectFirst(".views,.view-count,.video-views")?.text().orEmpty())
    var hearts=counter(info.selectFirst(".likes,.like-count,.favorites,.favourites,.heart-count")?.text().orEmpty())
    val row=info.selectFirst(".sub-title,.stats,.video-stats,.statistics")?:info
    val icons=row.select("svg,i,img").filter{it.closest("h6")==null}
    val numbers=icons.map{icon->
        val parent=icon.parent()
        val sibling=icon.nextSibling()
        val adjacent=when(sibling){
            is org.jsoup.nodes.TextNode->sibling.text()
            is Element->sibling.text()
            else->""
        }
        val value=counter(adjacent)?:counter(parent?.text().orEmpty())
        val kind=(icon.outerHtml()+" "+parent?.className().orEmpty()).lowercase()
        when{
            "eye" in kind || "view" in kind->views=views?:value
            "heart" in kind || "like" in kind || "fav" in kind->hearts=hearts?:value
        }
        value
    }
    if(row!==info && views==null && hearts==null){
        val pair=if(numbers.size==2) numbers else row.children().mapNotNull{counter(it.text())}
        if(pair.size==2)return pair[0] to pair[1]
    }
    return views to hearts
}



