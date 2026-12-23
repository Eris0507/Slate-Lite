package dev.slate
import org.junit.Assert.*
import org.junit.Test
class ShelfTest {
    val film=Film("a","A",duration=100000)
    @Test fun retention(){
        val row=Saved(Shelf.HISTORY,film,41000,1000)
        assertEquals(41000L,row.resume(1000+WEEK_MS-1))
        assertEquals(0L,row.resume(1000+WEEK_MS))
        assertEquals(0L,row.copy(position=99000).resume(2000))
        for(kind in listOf(Shelf.VIDEO,Shelf.ACTOR))assertFalse(row.copy(shelf=kind).expired(WEEK_MS*3))
    }
    @Test fun append(){
        val a=Page(listOf(film),"2")
        val b=Page(listOf(film,film.copy(id="b")),"3")
        val joined=appendPage(a,b,"2")
        assertEquals("3",joined.next)
        assertEquals(2,joined.items.size)
        assertEquals("",appendPage(joined,b,"3").next)
    }
    @Test fun pagination(){
        val f=Filter("popular",date="all")
        val html="""<div id="list_videos_1"></div><div class="pagination"><a href="#" data-parameters="sort_by:video_viewed;from:02">2</a></div>"""
        val next=WebPages.list(html,WebPages.listUrl(f,""),f).next
        assertEquals("2",next)
        assertEquals("https://jable.tv/hot/?sort_by=video_viewed&from=2",WebPages.listUrl(f,next).toString())
    }
}
