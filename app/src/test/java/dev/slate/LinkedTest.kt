package dev.slate
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

class LinkedTest {
    @Test fun actorHeader(){
        val f=Filter("models",tag="actor-a")
        val html="""<div class="model-info"><div class="avatar" style="background-image:url('/avatars/full.jpg')">A</div><h1>完整姓名</h1></div><div id="list_videos_1"></div>"""
        val page=WebPages.list(html,WebPages.listUrl(f,""),f)
        assertEquals("完整姓名",page.actor?.label)
        assertEquals("https://jable.tv/avatars/full.jpg",page.actor?.avatar)
    }
    @Test fun fallbackNameAndUntrustedPortrait(){
        val f=Filter("models",tag="actor-a")
        val html="""<meta property="og:title" content="完整姓名 - Jable.TV"><h1>完</h1><img class="model-avatar" src="https://example.org/a.jpg"><div id="list_videos_1"></div>"""
        val actor=WebPages.list(html,WebPages.listUrl(f,""),f).actor
        assertEquals("完整姓名",actor?.label)
        assertEquals("",actor?.avatar)
    }
    @Test fun nestedPortrait(){
        val actor=parse("""<a href="/models/123/"><span data-original-title="完整姓名"><img alt="完" data-original="/portrait.jpg"></span></a>""").links.first()
        assertEquals("完整姓名",actor.label)
        assertEquals("https://jable.tv/portrait.jpg",actor.avatar)
    }
    private fun parse(body:String)=WebPages.detail("<h1>Sample</h1>"+body,"sample",false)
    @Test fun originalLinks(){
        val d=parse("""<div id="site-content"><span>1 星期前</span>
            <a href="/models/912/" title="甲"><img data-src="https://assets.jable.tv/one.jpg"></a>
            <a href="/models/a-b/">乙</a>
            <a href="/categories/uniform/">//制服</a>
            <a href="/tags/new-item/">#新标签</a><a href="/tags/new-item/">重复</a>
            <div class="video-img-box"><a href="/tags/another/">不相关</a></div>
            <a href="https://example.org/models/spam/">广告</a></div>""")
        assertEquals("1 星期前",d.published)
        assertEquals(listOf("甲","乙","制服","新标签"),d.links.map{it.label})
        assertEquals("https://assets.jable.tv/one.jpg",d.links.first().avatar)
        assertEquals("/models/912/",WebPages.listUrl(Filter("models",tag=d.links.first().key),"").encodedPath)
        assertEquals("https://jable.tv/tags/new-item/?from=2",WebPages.listUrl(Filter("linked_tags",tag=d.links.last().key),"2").toString())
        assertEquals("/categories/uniform/",WebPages.listUrl(Filter("linked_categories",tag=d.links[2].key),"").encodedPath)
    }
    @Test fun noFabrication(){
        val d=parse("""<div class="comments">2 天前</div><a href="/models/a%2Fb/">bad</a>""")
        assertTrue(d.links.isEmpty())
        assertEquals("",d.published)
    }
    @Test fun actorSortUrls(){
        val urls=actorOrders.keys.map{WebPages.listUrl(Filter("models",tag="actor-a",sort=it),"2")}
        assertEquals(listOf("post_date_and_popularity","post_date","video_viewed","most_favourited"),urls.map{it.queryParameter("sort_by")})
        assertTrue(urls.all{it.encodedPath=="/models/actor-a/" && it.queryParameter("from")=="2"})
    }
    @Test fun age(){
        val now=Instant.parse("2026-01-08T00:00:00Z")
        assertEquals("1周前",publishedAge("2026-01-01T00:00:00Z",now))
        assertNull(publishedAge("2027-01-01T00:00:00Z",now))
    }
}

