package dev.slate

import org.junit.Test
import org.junit.Assert.*

class TagsTest {
    @Test fun inventory(){
        assertEquals(listOf("服装","身材","交合","玩法","剧情","角色","地点","杂项"),tagGroups.keys.toList())
        assertEquals(listOf(17,13,11,19,16,16,13,6),tagGroups.values.map{it.size})
        assertEquals(111,tagNames.size)
        assertEquals("黑丝",tagNames[initialTag])
    }
    @Test fun layoutAndSearch(){
        assertEquals("运动装",matchingTags("运动").getValue("服装")["sportswear"])
        assertTrue(matchingTags("不存在的标签").isEmpty())
        assertEquals(17,matchingTags("服装").getValue("服装").size)
        for((group,items) in tagGroups) assertEquals(items.toList(),visibleTags(group,""))
        assertEquals(listOf("sportswear" to "运动装"),visibleTags("角色","运动"))
    }
    @Test fun allRoutes(){
        for((group,entries) in tagGroups)for((id,title) in entries){
            assertTrue(title.isNotBlank())
            assertEquals(group,groupForTag(id))
            val filter=Filter("tags",tag=id)
            assertEquals("https://jable.tv/tags/$id/",WebPages.listUrl(filter,"").toString())
            assertEquals(id,filter.params()["tag"])
            val next=WebPages.listUrl(filter.copy(sort="最近更新"),"2")
            assertEquals("/tags/$id/",next.encodedPath)
            assertEquals("2",next.queryParameter("from"))
            assertEquals("post_date",next.queryParameter("sort_by"))
        }
    }
    @Test(expected=IllegalArgumentException::class) fun invalidTag(){
        WebPages.listUrl(Filter("tags",tag="../categories"),"")
    }
    @Test fun results(){
        val f=Filter("tags",tag="sportswear")
        val page=WebPages.list("""<div id="list_videos_1"><div class="video-img-box"><div class="detail"><h6><a href="/videos/sample/">Sample</a></h6></div></div></div><a rel="next" href="/tags/sportswear/?from=2">2</a>""",WebPages.listUrl(f,""),f)
        assertEquals("sample",page.items.single().id)
        assertEquals("2",page.next)
    }
}


