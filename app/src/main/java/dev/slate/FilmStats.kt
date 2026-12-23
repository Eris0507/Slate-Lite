package dev.slate

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*

internal fun readableCount(n:Long?)=n?.toString()?.reversed()?.chunked(3)?.joinToString(" ")?.reversed()?:"—"

@OptIn(ExperimentalLayoutApi::class)
@Composable fun FilmStats(f:Film,dense:Boolean=false){
    FlowRow(horizontalArrangement=Arrangement.spacedBy(if(dense)6.dp else 10.dp)){
        listOf(f.views,f.hearts).forEachIndexed { index,count->
            val label=if(index==0)"观看量" else "心形计数"
            Row(Modifier.clearAndSetSemantics { contentDescription=label+" "+(count?.toString()?:"暂无数据") },
                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(if(dense)2.dp else 4.dp)){
                Canvas(Modifier.size(if(dense)12.dp else 15.dp)){
                    val w=size.width
                    val line=Stroke(width=w*.095f)
                    val path=Path()
                    if(index==0){
                        path.moveTo(.05f*w,.5f*w)
                        path.cubicTo(.25f*w,.06f*w,.75f*w,.06f*w,.95f*w,.5f*w)
                        path.cubicTo(.75f*w,.94f*w,.25f*w,.94f*w,.05f*w,.5f*w)
                        drawCircle(muted,.125f*w)
                    }else{
                        path.moveTo(.5f*w,.88f*w)
                        path.cubicTo(-.38f*w,.25f*w,.30f*w,-.08f*w,.5f*w,.27f*w)
                        path.cubicTo(.70f*w,-.08f*w,1.38f*w,.25f*w,.5f*w,.88f*w)
                    }
                    path.close()
                    drawPath(path,muted,style=line)
                }
                Text(if(dense)compactCount(count) else readableCount(count),color=muted,fontSize=if(dense)11.sp else 13.sp,lineHeight=if(dense)15.sp else 20.sp)
            }
        }
    }
}

internal fun compactCount(n:Long?):String {
    if(n==null)return "—"
    if(n<10000)return n.toString()
    val unit=if(n>=100000000L)100000000L else 10000L
    val whole=n/unit
    val tenth=n%unit/(unit/10)
    return whole.toString()+(if(tenth==0L || whole>=100)"" else ".$tenth")+
        if(unit==10000L)"万" else "亿"
}
