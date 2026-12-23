package dev.slate

import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.*
import org.junit.Test
import java.net.SocketTimeoutException

class UpgradeTest {
    @Test fun defaults(){
        assertEquals(1f,Prefs().speed)
        assertEquals(2f,Prefs().copy(speed=2f).speed)
        assertEquals(listOf("热门","历史","收藏","标签","搜索","设置"),sections)
    }
    @Test fun labels(){
        val f=Filter("categories")
        val page=WebPages.list("""<a href="/categories/test-category/"><h6>站点名称</h6>123 部影片</a>
            <a href="/categories/chinese-subtitle/">chinese-subtitle</a>""",WebPages.listUrl(f,""),f)
        assertEquals("站点名称",page.names["test-category"])
        assertEquals("中文字幕",page.names["chinese-subtitle"])
        assertEquals("/categories/test-category/",WebPages.listUrl(f.copy(category=page.categories.first()),"").encodedPath)
    }
    @Test fun previews(){
        val card="""<div class="video-img-box"><div class="detail"><h6><a href="/videos/demo/">Demo</a></h6></div></div>"""
        val page=WebPages.latestPreview("<section><h2>最近更新</h2>$card</section><section><h2>熱門</h2>$card</section>")
        assertEquals("demo",page!!.items.single().id)
        assertTrue(page.notice.isNotBlank())
        assertNull(WebPages.latestPreview("<section><h2>熱門</h2>$card</section>"))
    }
    @Test fun retryLimits(){
        for(i in 0..3){
            assertEquals(i<3,canRetry(Status(503),i))
            assertEquals(i<3,canRetry(SocketTimeoutException(),i))
            for(code in listOf(401,403,404,429))assertFalse(canRetry(Status(code),i))
        }
    }
}
