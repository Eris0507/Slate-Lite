package dev.slate

import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.platform.testTag
import kotlinx.coroutines.*
import kotlin.math.*

const val guideText="横滑慢速微调，快速长滑大幅快进或后退，松手跳转。左侧上下滑调亮度，右侧上下滑调媒体音量。\n左右双击退进，长按临时调速，上下滑调速 0.5–4×，松开恢复原速。单击显示或隐藏控件。"

fun acceleratedSwipe(distance:Float,elapsedMs:Long):Float{
    val velocity=abs(distance)*1000f/elapsedMs.coerceAtLeast(80)
    val gain=1f+min(3f,velocity*velocity*.65f)+abs(distance)*2f
    return distance*gain
}
fun holdRate(up:Float,base:Float=2f)=((base+up*5f)*10).roundToInt().coerceIn(5,40)/10f

fun swipeTime(start:Long,total:Long,fraction:Float):Long {
    if(total<=0)return start
    val range=(total/12).coerceIn(30000L,300000L).coerceAtMost(total)
    return (start+(fraction*range).roundToLong()).coerceIn(0L,total)
}
enum class Motion { WAIT, SEEK, LIGHT, SOUND, HOLD }
fun motion(dx:Float,dy:Float,slop:Float,left:Boolean)=when {
    max(abs(dx),abs(dy))<slop->Motion.WAIT
    abs(dx)>=abs(dy)->Motion.SEEK
    left->Motion.LIGHT
    else->Motion.SOUND
}

@Composable fun GesturePad(tap:()->Unit,seek:(Boolean)->Unit,hold:(Float?)->Unit,
    g:Gestures=Gestures(),center:()->Unit={},exit:()->Unit={},zoom:(Float)->Unit={},swipe:(Motion,Float,Boolean?)->Unit={_,_,_->}){
    val toggle by rememberUpdatedState(center)
    val dismiss by rememberUpdatedState(exit)
    val scale by rememberUpdatedState(zoom)
    val single by rememberUpdatedState(tap)
    val twice by rememberUpdatedState(seek)
    val press by rememberUpdatedState(hold)
    val move by rememberUpdatedState(swipe)
    Box(Modifier.fillMaxSize().testTag("pad").pointerInput(g){
        coroutineScope {
            val scope=this
            var pending:Job?=null
            var lastTime=-10000L
            var lastSide=-1
            awaitEachGesture {
                val down=awaitFirstDown()
                down.consume()
                val right=down.position.x>=size.width/2
                val middle=down.position.x/size.width in .34f.. .66f
                val side=if(middle && g.pause)2 else if(right)1 else 0
                val cfg=viewConfiguration
                val second=side==lastSide && down.uptimeMillis-lastTime in cfg.doubleTapMinTimeMillis..cfg.doubleTapTimeoutMillis
                pending?.cancel()
                lastTime=-10000L
                var mode=Motion.WAIT
                var fraction=0f
                var released=false
                var exiting=false
                var elapsed=0L
                try {
                    while(true){
                        val event=if(mode==Motion.WAIT)withTimeoutOrNull((cfg.longPressTimeoutMillis-elapsed).coerceAtLeast(1L)){
                            awaitPointerEvent()
                        } else awaitPointerEvent()
                        if(event==null){
                            mode=Motion.HOLD
                            press(g.rate/10f)
                            continue
                        }
                        if(event.changes.size>1){
                            if(g.zoom){
                                var multi:PointerEvent=event
                                while(multi.changes.count{it.pressed}>=2){
                                    scale(multi.calculateZoom())
                                    multi.changes.forEach{it.consume()}
                                    multi=awaitPointerEvent()
                                }
                            }
                            break
                        }
                        val change=event.changes.singleOrNull()?:break
                        if(change.id!=down.id || change.isConsumed)break
                        elapsed=change.uptimeMillis-down.uptimeMillis
                        val delta=change.position-down.position
                        if(mode==Motion.WAIT){
                            mode=motion(delta.x,delta.y,cfg.touchSlop,!right)
                            if(mode==Motion.WAIT && elapsed>=cfg.longPressTimeoutMillis){
                                mode=Motion.HOLD
                                press(g.rate/10f)
                            }
                        }
                        if(mode==Motion.LIGHT || mode==Motion.SOUND){
                            if(exiting || (g.exit && middle && delta.y>0 && fraction==0f)){
                                exiting=true
                                if(!change.pressed){
                                    if(delta.y>size.height*.22f)dismiss()
                                    mode=Motion.WAIT
                                    break
                                }
                                change.consume()
                                continue
                            }
                            if(if(right)!g.sound else !g.light){mode=Motion.WAIT;break}
                        }
                        change.consume()
                        if(mode==Motion.HOLD){
                            val dy=(abs(delta.y)-cfg.touchSlop).coerceAtLeast(0f)
                            press(holdRate(-sign(delta.y)*dy/size.height.coerceAtLeast(1),g.rate/10f))
                        }else if(mode!=Motion.WAIT){
                            fraction=if(mode==Motion.SEEK){
                                if(change.position==change.previousPosition && fraction!=0f)fraction
                                else acceleratedSwipe(delta.x/size.width.coerceAtLeast(1),elapsed)
                            }
                                else -delta.y/size.height.coerceAtLeast(1)
                            move(mode,fraction,null)
                        }
                        if(!change.pressed){
                            released=true
                            if(mode==Motion.WAIT){
                                if(second){if(side==2)toggle() else twice(right)}
                                else{
                                    lastTime=change.uptimeMillis
                                    lastSide=side
                                    pending=scope.launch {delay(cfg.doubleTapTimeoutMillis);single()}
                                }
                            }
                            break
                        }
                    }
                }finally{
                    if(mode==Motion.HOLD)press(null)
                    else if(!exiting && mode!=Motion.WAIT)move(mode,fraction,released)
                }
            }
        }
    })
}
