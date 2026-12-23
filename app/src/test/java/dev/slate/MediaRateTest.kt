package dev.slate
import org.junit.Assert.*
import org.junit.Test
import okhttp3.*
import okhttp3.ResponseBody.Companion.toResponseBody
class MediaRateTest {
    @Test fun units(){
        assertEquals("0 B/s",rateText(0))
        assertEquals("1.5 KB/s",rateText(1500))
        assertEquals("2.50 MB/s",rateText(2500000))
    }
    @Test fun countsReadsAndResets(){
        val meter=MediaRate()
        val client=OkHttpClient.Builder().addInterceptor(meter).addInterceptor{chain->
            Response.Builder().request(chain.request()).code(200).message("OK").protocol(Protocol.HTTP_1_1)
                .body(ByteArray(64000).toResponseBody()).build()
        }.build()
        client.newCall(Request.Builder().url("https://example.invalid").build()).execute().use{
            assertEquals(0L,meter.sample())
            it.body!!.bytes()
            assertTrue(meter.sample()>0)
            assertEquals(0L,meter.sample())
        }
    }
}
