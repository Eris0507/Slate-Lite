package dev.slate

import org.junit.Assert.*
import org.junit.Test
import org.json.JSONObject

class RulesTest {
    private fun payload(id:String)=JSONObject().put("id",id).put("title","test-$id")
        .put("media",JSONObject().put("id",id).put("url","https://jable.tv/test/$id?sig=x%2By"))
    @Test fun preservesIdentity(){
        listOf("a-1","b-2","c-3").forEach {
            val d=parseDetail(it,payload(it))
            assertEquals(it,d.film.id)
            assertEquals("https://jable.tv/test/$it?sig=x%2By",d.stream)
        }
    }
    @Test(expected=IllegalArgumentException::class) fun mismatchedDetail(){parseDetail("b",payload("a"))}
    @Test(expected=IllegalArgumentException::class) fun mismatchedStream(){
        val j=payload("a")
        j.getJSONObject("media").put("id","b")
        parseDetail("a",j)
    }
    @Test fun rejectsOtherSources(){
        listOf("http://jable.tv","https://jable.tv.example.org","https://eviljable.tv").forEach{
            assertTrue(runCatching{trusted(it)}.isFailure)
        }
    }
    @Test fun seeking(){
        assertEquals(5000L,jump(10000,false,20000))
        assertEquals(15000L,jump(10000,true,20000))
        assertEquals(0L,jump(100,false,20000))
        assertEquals(20000L,jump(19000,true,20000))
    }
    @Test fun completion(){
        assertFalse(finished(0,0));assertFalse(finished(9000,10000));assertTrue(finished(9600,10000))
        assertFalse(finished(970000,1000000));assertTrue(finished(990000,1000000))
    }
    @Test fun releaseReturnsToOne(){
        assertEquals(2f,holdRate(0f));assertEquals(3f,gestureSpeed(3f));assertEquals(1f,gestureSpeed(null))
    }
    @Test fun actualHeightsOnly(){
        assertEquals(0,quality(720,listOf(360,1080)))
        assertEquals(720,quality(720,listOf(720,1080)))
    }
    @Test fun filters(){
        val f=Filter("search"," word ","a","recent")
        assertEquals("word",f.params()["q"])
        assertEquals("a",f.copy(query="").params()["category"])
        assertFalse("q" in f.copy(query="").params())
    }
}

