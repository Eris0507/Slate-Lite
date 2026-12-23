package dev.slate

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

private val symbols=listOf(
    "M12 22 C4 22 2 14 6 9 L8 12 C11 9 12 6 11 2 C19 7 21 12 19 17 Q17 22 12 22 Z M10 21 Q7 18 12 13 Q17 18 14 21",
    "M3 10 C5 0 21 1 21 12 C21 23 6 24 3 15 M3 5 L3 10 L8 10 M12 7 L12 12 L16 14",
    "M12 2 L15 8.5 L22 9.5 L17 14.5 L18 21.5 L12 18 L6 21.5 L7 14.5 L2 9.5 L9 8.5 Z",
    "M3 4 Q3 3 4 3 L12 3 L22 13 L13 22 L3 12 Z M8 7 L8 8",
    "M18 10.5 C18 20.5 3 20.5 3 10.5 C3 .5 18 .5 18 10.5 Z M16 16 L22 22",
    "M3 6 H7 M13 6 H21 M3 18 H11 M17 18 H21 M7 6 C7 2 13 2 13 6 C13 10 7 10 7 6 Z M11 18 C11 14 17 14 17 18 C17 22 11 22 11 18 Z"
).map { PathParser().parsePathString(it).toPath() }

@Composable internal fun PortraitDock(selected:Int,choose:(Int)->Unit){
    Surface(Modifier.widthIn(max=600.dp).fillMaxWidth().padding(horizontal=8.dp,vertical=8.dp),
        shape=RoundedCornerShape(24.dp),color=panel,border=BorderStroke(1.dp,border)){
        Row(Modifier.selectableGroup().padding(4.dp),verticalAlignment=Alignment.CenterVertically){
            sections.forEachIndexed { i,label->
                val active=selected==i
                val tint=if(active)Color.White else muted
                Column(Modifier.weight(1f).heightIn(min=58.dp).clip(RoundedCornerShape(20.dp))
                    .background(if(active)Color(0xff1e40af) else Color.Transparent)
                    .selectable(active,role=Role.Tab){choose(i)}.padding(vertical=5.dp),
                    horizontalAlignment=Alignment.CenterHorizontally,
                    verticalArrangement=Arrangement.spacedBy(3.dp,Alignment.CenterVertically)){
                    Canvas(Modifier.size(22.dp)){
                        scale(size.width/24f,size.height/24f,androidx.compose.ui.geometry.Offset.Zero){
                            drawPath(symbols[i],tint,style=Stroke(1.85f,cap=StrokeCap.Round,join=StrokeJoin.Round))
                        }
                    }
                    Text(label,color=tint,fontSize=13.sp,lineHeight=17.sp,
                        fontWeight=if(active)FontWeight.Bold else FontWeight.Medium)
                }
            }
        }
    }
}
