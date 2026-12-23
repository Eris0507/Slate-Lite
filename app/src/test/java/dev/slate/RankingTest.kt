package dev.slate

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class RankingTest {
    private fun html(id:String,selected:String="",options:String="")="""
        <ul>$options<li class="active"><a href="#">$selected</a></li></ul>
        <div id="list_videos_hot"><div class="video-img-box"><div class="detail"><h6>
        <a href="/videos/$id/">Title $id</a></h6></div></div></div>
    """
    @Test fun fourResults()=runBlocking {
        val session=RankingSession()
        val ids=listOf("week","month","today","all").map {period->
            session.load(Filter("popular",date=period),""){ url->
                when(url.queryParameter("sort_by")){
                    "video_viewed"->html("all-a","所有時間")
                    "video_viewed_month"->html("month-b","本月熱門")
                    "video_viewed_today"->html("today-c","今日熱門")
                    null->html("week-d","本週熱門")
                    else->error("unknown order")
                }
            }.items.single().id
        }
        assertEquals(listOf("week-d","month-b","today-c","all-a"),ids)
    }
    @Test fun placeholderLinkIsNotConfirmation()=runBlocking{
        val session=RankingSession()
        val err=runCatching{session.load(Filter("popular",date="today"),""){html("same")+"<div class=quota></div><div class=pagination><a href=#>2</a></div>"}}.exceptionOrNull()
        assertTrue(err is PageProblem)
    }
    @Test fun rejectsIgnoredPeriod()=runBlocking {
        for(label in listOf("本週熱門","")){
            val session=RankingSession()
            val err=runCatching{session.load(Filter("popular",date="month"),""){html("same",label)}}.exceptionOrNull()
            assertTrue(err is PageProblem)
        }
    }
    @Test fun honorsPublishedParameterAndPagination()=runBlocking{
        val session=RankingSession()
        session.load(Filter("popular"),""){html("wk","本週熱門","""<a data-parameters="sort_by:video_viewed_day;from:1">今日熱門</a>""")}
        val next=session.load(Filter("popular",date="today"),"2"){url->
            assertEquals("video_viewed_day",url.queryParameter("sort_by"))
            assertEquals("2",url.queryParameter("from"))
            assertFalse(url.queryParameterNames.contains("mode"))
            html("item2","今日熱門")
        }
        assertEquals("item2",next.items.single().id)
    }
    @Test fun rejectMarkedMismatchEvenIfCardsDiffer()=runBlocking{
        val session=RankingSession()
        session.load(Filter("popular"),""){html("a","本週熱門")}
        val problem=runCatching{session.load(Filter("popular",date="all"),""){html("b","本週熱門")}}.exceptionOrNull()
        assertTrue(problem is PageProblem)
    }
}

