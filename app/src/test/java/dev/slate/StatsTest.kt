package dev.slate
import org.junit.Assert.*
import org.junit.Test
class StatsTest {
    @Test fun countsStayWithTheirCards(){
        fun card(id:String,row:String)="""<div class="video-img-box"><div class="detail"><h6><a href="/videos/$id/">Title 777</a></h6><div class="sub-title">$row</div></div></div>"""
        val html=card("a","""<span><svg><use href="#icon-eye"/></svg>1 244 819</span><span><svg class="heart"></svg>18,156</span>""")+
            card("b","""<span><i class="eye"></i>0</span>""")+card("c","")
        val f=Filter("home")
        val items=WebPages.list(html,WebPages.listUrl(f,""),f).items
        assertEquals(listOf(1244819L,0L,null),items.map{it.views})
        assertEquals(listOf(18156L,null,null),items.map{it.hearts})
        assertEquals("1 244 819",readableCount(items.first().views))
        assertEquals("—",readableCount(null))
    }
}
