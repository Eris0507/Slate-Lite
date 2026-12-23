package dev.slate

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlin.math.abs

enum class Glyph(val title:String){
    PLAY("播放"),PAUSE("暂停"),REWIND("后退 5 秒"),FORWARD("前进 5 秒"),
    BACK("返回"),EXPAND("全屏"),SHRINK("退出全屏"),LOCK("锁定旋转"),UNLOCK("解除旋转锁定"),
    MORE("播放选项"),FIT("适应画面"),CROP("填满画面")
}
@Composable fun PadButton(icon:Glyph,size:Int=48,center:Boolean=false,seconds:Int=5,click:()->Unit){
    IconButton(onClick=click,modifier=Modifier.size(size.dp).clip(CircleShape)
        .background(if(center) Color.White else if(size>48) Color.Black.copy(.54f) else Color.Transparent)
        .semantics{contentDescription=icon.title.replace("5 秒","$seconds 秒")}){
        val color=if(center)ink else Color.White
        Box(contentAlignment=Alignment.Center){
            Canvas(Modifier.size((if(size>48)36 else 25).dp)){
                val u=this.size.width/24f
                fun at(x:Int,y:Int)=Offset(x*u,y*u)
                fun line(x:Int,y:Int,a:Int,b:Int)=drawLine(color,at(x,y),at(a,b),1.9f*u,StrokeCap.Round)
                fun triangle(x:Int,d:Int){
                    val p=Path().apply{moveTo(x*u,4*u);lineTo((x+12*d)*u,12*u);lineTo(x*u,20*u);close()}
                    drawPath(p,color)
                }
                when(icon){
                    Glyph.PLAY->triangle(7,1)
                    Glyph.PAUSE->for(x in listOf(6,14))drawRoundRect(color,at(x,4),Size(4*u,16*u),CornerRadius(u))
                    Glyph.BACK->{line(4,12,20,12);line(4,12,12,4);line(4,12,12,20)}
                    Glyph.REWIND,Glyph.FORWARD->{
                        val f=icon==Glyph.FORWARD
                        drawArc(color,if(f)-60f else 240f,if(f)305f else -305f,false,at(3,4),Size(18*u,18*u),style=Stroke(1.6f*u,cap=StrokeCap.Round))
                        val x=if(f)17 else 7
                        line(x,5,x,1);line(x,5,12,5)
                    }
                    Glyph.MORE->for(x in 5..19 step 7)drawCircle(color,1.65f*u,at(x,12))
                    Glyph.LOCK,Glyph.UNLOCK->{
                        drawRoundRect(color,at(5,10),Size(14*u,11*u),CornerRadius(2*u),Stroke(1.8f*u))
                        drawArc(color,180f,if(icon==Glyph.LOCK)180f else 135f,false,at(8,3),Size(8*u,12*u),style=Stroke(1.8f*u))
                        line(12,14,12,17)
                    }
                    Glyph.FIT,Glyph.CROP->{
                        drawRect(color,at(2,5),Size(20*u,14*u),style=Stroke(1.5f*u))
                        drawRect(color,at(6,8),Size(12*u,8*u),style=Stroke(1.5f*u))
                    }
                    else->for(x in listOf(-1,1))for(y in listOf(-1,1)){
                        val outer=if(icon==Glyph.EXPAND)9 else 4
                        val a=12+x*outer; val b=12+y*outer
                        line(a,b,12+x*(13-outer),b);line(a,b,a,12+y*(13-outer))
                    }
                }
            }
            if(icon==Glyph.FORWARD || icon==Glyph.REWIND)Text("$seconds",color=color,fontWeight=FontWeight.Bold,fontSize=14.sp)
        }
    }
}

@Composable fun SeekBadge(from:Long,to:Long,total:Long){
    val diff=to-from
    Column(Modifier.background(Color(0xe6101726),RoundedCornerShape(14.dp)).padding(horizontal=24.dp,vertical=12.dp),
        horizontalAlignment=Alignment.CenterHorizontally){
        Text((if(diff>=0)"快进  +" else "后退  −")+clock(abs(diff)),color=blue,fontWeight=FontWeight.SemiBold)
        Text(clock(to),fontSize=28.sp,lineHeight=36.sp,color=Color.White,fontWeight=FontWeight.Bold)
        LinearProgressIndicator(progress={to.toFloat()/total.coerceAtLeast(1)},modifier=Modifier.width(158.dp).padding(top=8.dp),
            color=blue,trackColor=Color.White.copy(.25f))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun Timeline(position:Long,total:Long,onMove:(Float)->Unit,finish:()->Unit,phone:Boolean=false){
    val stamp=if(phone)Modifier.widthIn(max=76.dp) else Modifier
    val stampSize=if(phone)with(androidx.compose.ui.platform.LocalDensity.current){14.dp.toSp()} else 14.sp
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
        Text(clock(position),stamp,maxLines=if(phone)1 else Int.MAX_VALUE,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis,color=Color.White,fontSize=stampSize)
        Slider(position.toFloat().coerceIn(0f,total.coerceAtLeast(1).toFloat()),onMove,
            Modifier.weight(1f).padding(horizontal=if(phone)3.dp else 12.dp).height(48.dp).semantics{contentDescription="播放进度"},
            enabled=total>0,valueRange=0f..total.coerceAtLeast(1).toFloat(),onValueChangeFinished=finish,
            thumb={Box(Modifier.size(15.dp).background(Color.White,CircleShape))},
            track={state->Box(Modifier.fillMaxWidth().height(4.dp).background(Color.White.copy(.33f),CircleShape)){
                val p=(state.value/total.coerceAtLeast(1)).coerceIn(0f,1f)
                if(p>0)Box(Modifier.fillMaxWidth(p).fillMaxHeight().background(focusBlue,CircleShape))
            }})
        Text(if(total>0)clock(total) else "--:--",stamp,maxLines=if(phone)1 else Int.MAX_VALUE,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis,color=Color.White,fontSize=stampSize)
    }
}
