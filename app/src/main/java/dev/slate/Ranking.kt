package dev.slate

import okhttp3.HttpUrl
import org.jsoup.nodes.Document

val rankSort=mapOf("all" to "video_viewed","month" to "video_viewed_month",
    "week" to "video_viewed_week","today" to "video_viewed_today")

private fun periodOf(label:String):String?=when(label.replace(Regex("\\s+"),"").lowercase()){
    "所有時間","所有时间","全部时间","alltime"->"all"
    "本月熱門","本月热门","thismonth","monthly"->"month"
    "本週熱門","本周熱門","本周热门","thisweek","weekly"->"week"
    "今日熱門","今日热门","today","daily"->"today"
    else->null
}

data class RankInfo(val selected:String?,val sorts:Map<String,String>)

fun rankingInfo(doc:Document,url:HttpUrl):RankInfo {
    val choices=mutableMapOf<String,String>()
    val marked=mutableSetOf<String>()
    val param=Regex("""(?:^|[;,&\s])sort_by\s*[:=]\s*([a-z0-9_]+)""")
    val valid=Regex("video_viewed(?:_[a-z0-9_]{1,32})?")
    val paging=mutableSetOf<String>()
    for(el in doc.select("a,li,button,option,[data-parameters]")){
        val range=periodOf(el.text())
        val pager=el.closest(".pagination")!=null || el.attr("rel")=="next"
        if(range==null && !pager)continue
        val direct=el.attr("data-sort-by").ifBlank{
            param.find(el.attr("data-parameters"))?.groupValues?.get(1).orEmpty()
        }
        val value=direct.ifBlank{
            el.attr("href").takeIf{it.substringBefore("#").contains("sort_by=")}?.let{url.resolve(it)}?.takeIf{it.host==url.host && it.encodedPath==url.encodedPath &&
                it.queryParameterNames.none { key->key in setOf("mode","function","action") }}?.queryParameter("sort_by").orEmpty()
        }
        if(pager && valid.matches(value))paging+=value
        if(range==null)continue
        if(valid.matches(value))choices[range]=value
        if(el.hasClass("active") || el.hasClass("selected") || el.hasClass("current") ||
            el.hasAttr("selected") || el.attr("aria-selected")=="true" || el.attr("aria-current")=="page")marked+=range
    }
    val unique=choices.filterValues{value->choices.values.count{it==value}==1}
    val viaPaging=(rankSort+unique).entries.singleOrNull{it.value==paging.singleOrNull()}?.key
    return RankInfo(marked.singleOrNull()?:viaPaging,unique)
}

class RankingSession {
    private val sorts=mutableMapOf<String,String>()
    private val results=mutableMapOf<Pair<String,String>,List<String>>()
    @Synchronized private fun address(f:Filter,cursor:String):HttpUrl {
        val url=WebPages.listUrl(f,cursor)
        return sorts[f.date]?.let{url.newBuilder().setQueryParameter("sort_by",it).build()}?:url
    }
    @Synchronized private fun accept(f:Filter,cursor:String,page:Page,info:RankInfo):Page {
        sorts.putAll(info.sorts)
        val label=hotRanges.getValue(f.date)
        if(info.selected!=null && info.selected!=f.date){
            throw PageProblem("请求「$label」，网站返回「"+hotRanges[info.selected]+"」。已停止展示错误榜单。")
        }
        val ids=page.items.map{it.id}
        val identical=results.any{(key,prior)->key.first!=f.date && key.second==cursor && prior==ids}
        if(ids.isNotEmpty() && identical && info.selected==null && f.date!="week"){
            throw PageProblem("「$label」与已加载的其他榜单顺序完全相同，网站未确认时间范围。")
        }
        if(cursor.isNotBlank() && ids.isNotEmpty() && results[f.date to ""]==ids)
            throw PageProblem("网站重复返回了第一页，已停止翻页。")
        if(cursor.isEmpty())results.keys.removeAll{it.first==f.date}
        results[f.date to cursor]=ids
        return page
    }
    suspend fun load(f:Filter,cursor:String,read:suspend(HttpUrl)->String):Page{
        if(f.date!="week" && synchronized(this){results["week" to ""]==null}){
            val week=f.copy(date="week")
            val url=address(week,"")
            val doc=WebPages.document(read(url),url)
            accept(week,"",WebPages.parseList(doc,url,week),rankingInfo(doc,url))
        }
        val url=address(f,cursor)
        val doc=WebPages.document(read(url),url)
        return accept(f,cursor,WebPages.parseList(doc,url,f),rankingInfo(doc,url))
    }
}

