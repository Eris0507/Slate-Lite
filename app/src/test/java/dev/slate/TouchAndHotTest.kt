package dev.slate

import org.junit.Assert.*
import org.junit.Test

class TouchAndHotTest {
    @Test fun distanceAndVelocity(){
        val slow=acceleratedSwipe(.4f,900)
        val fast=acceleratedSwipe(.4f,140)
        assertTrue(fast>slow && acceleratedSwipe(.7f,140)>fast)
        assertEquals(-fast,acceleratedSwipe(-.4f,140))
        assertEquals(0L,swipeTime(5000,900000,-fast))
        assertEquals(2f,holdRate(0f));assertEquals(4f,holdRate(.6f))
        assertEquals(.5f,holdRate(-.6f));assertEquals(1f,holdRate(-.2f))
    }
    @Test fun defaultWeekAndPaging(){
        val f=Filter("popular")
        assertEquals("https://jable.tv/hot/",WebPages.listUrl(f,"").toString())
        assertEquals(listOf("所有时间","本月热门","本周热门","今日热门"),hotRanges.values.toList())
        hotRanges.keys.forEach{range->
            val url=WebPages.listUrl(f.copy(date=range,sort="最多观看"),"3")
            assertNull(url.queryParameter("t"))
            assertEquals(if(range=="week")null else rankSort.getValue(range),url.queryParameter("sort_by"))
            assertEquals("3",url.queryParameter("from"))
        }
    }
    @Test fun readsCount(){
        val f=Filter("popular")
        val p=WebPages.list("<h2>熱門影片</h2><p>23,091 部影片</p><div id='list_videos_x'></div>",WebPages.listUrl(f,""),f)
        assertEquals("23,091",p.countText)
    }
    @Test fun dragPreview(){
        assertEquals(250000L,swipeTime(100000,9000000,.5f))
        assertEquals(50000L,swipeTime(100000,1200000,-.5f))
        assertEquals(0L,swipeTime(1000,40000,-1f))
        assertEquals(40000L,swipeTime(39000,40000,1f))
        assertEquals(9000L,swipeTime(9000,0,.9f))
    }
    @Test fun motionAxis(){
        assertEquals(Motion.WAIT,motion(3f,4f,10f,true))
        assertEquals(Motion.SEEK,motion(-30f,8f,10f,false))
        assertEquals(Motion.LIGHT,motion(1f,-30f,10f,true))
        assertEquals(Motion.SOUND,motion(1f,30f,10f,false))
    }
    @Test fun newPool(){
        val old=http
        renewConnections()
        assertNotSame(old.connectionPool,http.connectionPool)
        assertNotSame(old.dispatcher,http.dispatcher)
        assertFalse(canRetry(Status(403),0))
    }
}

