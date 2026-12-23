package dev.slate

import okhttp3.*
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

class MediaEdgeTest {
    private val MEDIA_EDGE="akuma-trstin.mushroomtrack.com"
    private val base="https://$MEDIA_EDGE"
    private val link="$base/film/master.m3u8?sig=a%2Bb&expires=42"
    private fun parse(url:String)=WebPages.detail(
        """<meta property="og:title" content="Test"><script>var hlsUrl = '$url';</script>""","example-001",false)
    private fun probe(client:OkHttpClient,url:String) {
        val local=client.newBuilder().addInterceptor { chain->
            val r=chain.request()
            assertEquals(url,r.url.toString())
            assertNull(r.header("Cookie"))
            assertNull(r.header("Authorization"))
            assertNull(r.header("Referer"))
            Response.Builder().protocol(Protocol.HTTP_1_1).request(r).code(200).message("OK").body("".toResponseBody()).build()
        }.build()
        val request=Request.Builder().url(url).header("Cookie","test").header("Authorization","test").header("Referer","test").build()
        local.newCall(request).execute().close()
    }
    @Test fun acceptsOnlySelectedMedia(){
        val d=parse(link)
        assertEquals(link,d.stream)
        assertEquals("",d.issue)
        val client=playbackClient(d)
        assertFalse(client.followRedirects)
        probe(client,link)
        probe(client,"$base/film/720.m3u8")
        probe(client,"$base/film/123.ts")
    }
    @Test fun noCatalogOrImageAccess(){
        assertThrows(IOException::class.java){probe(http,link)}
        probe(playbackClient(parse("https://jable.tv/film.m3u8")),link)
        probe(playbackClient(parse(link)),"https://other.mushroomtrack.com/test.ts")
        probe(playbackClient(parse(link)),"https://a.b.cdnlab.live/test.ts")
    }
    @Test fun noNewHostsOrDowngrade(){
        val client=playbackClient(parse(link))
        listOf("https://$MEDIA_EDGE.example","https://notmushroomtrack.com","http://$MEDIA_EDGE",
            "$base:8443","https://user@$MEDIA_EDGE").forEach{
            assertTrue(parse("$it/master.m3u8").stream.isEmpty())
            assertThrows(IOException::class.java){probe(client,"$it/1.ts")}
        }
    }
    @Test fun reportedP05HostIsMediaOnly(){
        val host="qeibj-ksmsn.alonestreaming.com"
        val url="https://$host/film/master.m3u8"
        val d=parse(url)
        assertEquals(d.issue,url,d.stream)
        val client=playbackClient(d)
        probe(client,url)
        probe(client,"https://$host/film/1.ts")
        assertThrows(IOException::class.java){probe(http,url)}
        listOf("http://$host","https://$host:8443","https://user@$host","https://$host.example","https://other.alonestreaming.com").forEach {
            assertTrue(parse("$it/master.m3u8").stream.isEmpty())
            assertThrows(IOException::class.java){probe(client,"$it/1.ts")}
        }
    }
    @Test fun rotatingMediaNodesStayWithinProvider(){
        val first="https://abcde-fghij.alonestreaming.com/master.m3u8"
        val d=parse(first)
        assertEquals(d.issue,first,d.stream)
        val client=playbackClient(d)
        probe(client,first)
        probe(client,"https://klmno-pqrst.alonestreaming.com/segment.ts")
        assertThrows(IOException::class.java){probe(http,first)}
        listOf("alonestreaming.com","a.abcde-fghij.alonestreaming.com",
            "abcde-fghij.alonestreaming.com.example","abcde-fghijXalonestreaming.com").forEach {
            assertTrue(parse("https://$it/master.m3u8").stream.isEmpty())
            assertThrows(IOException::class.java){probe(client,"https://$it/1.ts")}
        }
    }

    @Test fun approvalIsScopedToOneRegistrableDomain(){
        val link="https://one.example.co.uk/v/master.m3u8?sig=sample"
        val pending=parse(link)
        assertTrue(pending.issue.startsWith("P05"))
        assertEquals("",pending.authorize(setOf("co.uk")).stream)
        val d=pending.authorize(setOf("example.co.uk"))
        assertEquals(link,d.stream)
        assertEquals("",d.issue)
        val client=playbackClient(d)
        probe(client,"https://another.example.co.uk/1.ts")
        listOf("https://example.co.uk.other.net","http://one.example.co.uk",
            "https://one.example.co.uk:444","https://user@one.example.co.uk").forEach{
            assertThrows(IOException::class.java){probe(client,"$it/1.ts")}
        }
        assertThrows(IOException::class.java){probe(http,link)}
        assertTrue(pending.authorize(emptySet()).stream.isEmpty())
    }
    @Test fun noApprovalForUnsafeTargets(){
        listOf("http://cdn.example.com","https://127.0.0.1","https://localhost",
            "https://cdn.example.com:444","https://user@cdn.example.com").forEach {
            assertNull(parse("$it/master.m3u8").pending)
        }
        listOf("127.0.0.1","10.0.0.1","169.254.1.1","192.168.1.1","::1","fd00::1","100.64.0.1").forEach{
            assertFalse(PublicMediaDns.publicAddress(java.net.InetAddress.getByName(it)))
        }
    }
    @Test fun phoneLayoutBounds(){
        listOf(320 to 568,360 to 800,412 to 915,480 to 900,1024 to 768,1280 to 800).forEach{(w,h)->
            assertEquals(w<=480,narrowPortrait(w,h>w))
            assertFalse(narrowPortrait(h,w>h))
        }
        assertFalse(narrowPortrait(481,true))
        assertFalse(narrowPortrait(360,false))
    }
}

