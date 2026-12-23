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
@Composable fun FilmStats(f:Film){
    FlowRow(horizontalArrangement=Arrangement.spacedBy(10.dp)){
        listOf(f.views,f.hearts).forEachIndexed { index,count->
            val label=if(index==0)"观看量" else "心形计数"
            Row(Modifier.clearAndSetSemantics { contentDescription=label+" "+(count?.toString()?:"暂无数据") },
                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)){
                Canvas(Modifier.size(15.dp)){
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
                Text(readableCount(count),color=muted,fontSize=13.sp,lineHeight=20.sp)
            }
        }
    }
}
