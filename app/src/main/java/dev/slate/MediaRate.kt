package dev.slate

import okhttp3.*
import okio.*
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

class MediaRate:Interceptor {
    private val bytes=AtomicLong()
    private var last=System.nanoTime()
    @Synchronized fun sample():Long{
        val now=System.nanoTime()
        val elapsed=(now-last).coerceAtLeast(1)
        last=now
        return (bytes.getAndSet(0)*1e9/elapsed).toLong()
    }
    override fun intercept(chain:Interceptor.Chain):Response{
        val response=chain.proceed(chain.request())
        val body=response.body?:return response
        if(!response.isSuccessful)return response
        val counted=object:ForwardingSource(body.source()){
            override fun read(sink:Buffer,byteCount:Long):Long{
                val n=super.read(sink,byteCount)
                if(n>0)bytes.addAndGet(n)
                return n
            }
        }.buffer()
        return response.newBuilder().body(object:ResponseBody(){
            override fun contentLength()=body.contentLength()
            override fun contentType()=body.contentType()
            override fun source()=counted
        }).build()
    }
}
fun rateText(bytes:Long)=when{
    bytes>=1000000->String.format(Locale.ROOT,"%.2f MB/s",bytes/1000000.0)
    bytes>=1000->String.format(Locale.ROOT,"%.1f KB/s",bytes/1000.0)
    else->"$bytes B/s"
}
