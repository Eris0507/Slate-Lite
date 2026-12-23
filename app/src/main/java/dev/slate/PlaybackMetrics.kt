package dev.slate

import android.os.SystemClock.elapsedRealtime
import androidx.media3.common.Player

internal class PlaybackMetrics {
    private val start=elapsedRealtime()
    private var first:Long?=null
    private var seeking:Long?=null
    private var resume:Long?=null
    private var stalls=0
    private var waiting=false
    fun seek(){seeking=elapsedRealtime()}
    fun rendered(){
        val now=elapsedRealtime()
        if(first==null)first=now-start
        seeking?.let{resume=now-it;seeking=null}
    }
    fun state(state:Int){
        if(state==Player.STATE_BUFFERING && !waiting && first!=null && seeking==null)stalls++
        waiting=state==Player.STATE_BUFFERING
    }
    fun report():String{
        val heap=with(Runtime.getRuntime()){(totalMemory()-freeMemory())/1048576}
        return "首帧 ${first?:"—"} ms · 卡顿 $stalls 次\n跳转至出帧 ${resume?:"—"} ms · Java 堆 $heap MiB"
    }
}
