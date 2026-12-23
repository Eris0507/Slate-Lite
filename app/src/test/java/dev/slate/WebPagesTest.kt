package dev.slate

import org.junit.Assert.*
import org.junit.Test

class WebPagesTest {
    private val search=Filter("search","x & y")
    private val addr=WebPages.listUrl(search,"")
    private fun card(id:String,extra:String="")="""
        <div class="video-img-box">$extra<img data-src="/cover.jpg">
        <span class="label">02:01</span><div class="detail"><h6>
        <a href="/videos/$id/">Title $id</a></h6></div></div>"""
    private val head="""<meta property="og:title" content="Title a"><link rel="canonical" href="/videos/a/">"""
    private val media="""<script>var hlsUrl = 'https://media.jable.tv/a.m3u8?key=a%2Bb&exp=321';</script>"""
    @Test fun searchTagsRequireSiteLinks(){
        val data=card("a","<a href='/tags/a/'>A</a><a href='https://example.org/tags/b/'>B</a>")
        assertEquals(setOf("a"),WebPages.list(data,addr,search).items.single().tags)
    }
    @Test fun listMapping(){
        val page=WebPages.list("""<div id="list_videos_x">${card("a")}${card("a")}${card("b","<span class='ribbon-top-left'>會員</span>")}</div>
            <a rel="next" href="/search/?from=2"></a>""",addr,search)
        assertEquals(listOf("a"),page.items.map{it.id})
        assertEquals(121000L,page.items.single().duration)
        assertEquals("https://jable.tv/cover.jpg",page.items.single().cover)
        assertEquals("2",page.next)
        assertEquals("x & y",addr.queryParameter("q"))
    }
    @Test fun signedStream(){
        val d=WebPages.detail(head+media+card("b"),"a")
        assertEquals("https://media.jable.tv/a.m3u8?key=a%2Bb&exp=321",d.stream)
        assertEquals("b",d.related.single().id)
        assertEquals("Title a",d.film.title)
    }
    @Test fun htmlVideo(){
        assertEquals("https://jable.tv/a.m3u8",WebPages.detail(head+"<video><source src='/a.m3u8'></video>","a").stream)
    }
    @Test fun category(){
        val f=Filter("categories")
        val p=WebPages.list("<a href='/categories/travel/'>Travel</a>",WebPages.listUrl(f,""),f)
        assertEquals("travel",p.categories.single())
        assertEquals("/categories/travel/",WebPages.listUrl(f.copy(category=p.categories.single()),"").encodedPath)
    }
    @Test(expected=PageProblem::class) fun mismatch(){WebPages.detail(head+media,"b")}
    @Test(expected=PageProblem::class) fun ambiguous(){WebPages.detail(head+media+"<video src='/b.m3u8'></video>","a")}
    @Test(expected=PageProblem::class) fun challenge(){WebPages.list("<title>Just a moment...</title>",addr,search)}
    @Test(expected=PageProblem::class) fun foreignStream(){WebPages.detail(head+media.replace("media.jable.tv","external.example"),"a")}
    @Test(expected=PageProblem::class) fun unrelatedLink(){WebPages.detail(head+"<a href='/a.m3u8'>Ad</a>","a")}
    @Test fun jsonPlayer(){
        val d=WebPages.detail(head+"""<script>{"hls_url":"\/clip.m3u8?a=1\u0026b=2"}</script>""","a")
        assertEquals("https://jable.tv/clip.m3u8?a=1&b=2",d.stream)
    }
    @Test fun playerCall(){
        assertEquals("https://jable.tv/a.m3u8",WebPages.detail(head+"<script>hls.loadSource('/a.m3u8')</script>","a").stream)
    }
    @Test fun lazyVideo(){
        assertEquals("https://jable.tv/a.m3u8",WebPages.detail(head+"<video data-hls='/a.m3u8'></video>","a").stream)
    }
    @Test fun diagnostics(){
        val examples=listOf("","<video src='/a.mp4'></video>",media+"<video src='/b.m3u8'></video>",
            media.replace("https:","http:"),media.replace("media.jable.tv","external.example"),media.replace("jable.tv","jable.tv:8080"))
        examples.forEachIndexed { i,s->
            val d=WebPages.detail(head+s,"a",false)
            assertTrue(d.stream.isBlank())
            assertTrue(d.issue.startsWith("P0"+(i+1)))
            assertFalse(d.issue.contains("key="))
        }
    }
}
