package dev.slate

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

val hotRanges=linkedMapOf("all" to "所有时间","month" to "本月热门","week" to "本周热门","today" to "今日热门")

val actorOrders=listOf("近期最佳","最近更新","最多观看","最高收藏").associateWith{it}

@Composable fun HotHeader(current:String,choices:Map<String,String> = hotRanges,choose:(String)->Unit){
    Box(Modifier.fillMaxWidth().padding(top=6.dp),contentAlignment=Alignment.Center){
        val phone=phonePortrait() && (androidx.compose.ui.platform.LocalDensity.current.fontScale>1.05f || (choices.size>2 && androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.width / androidx.compose.ui.platform.LocalDensity.current.density<360f))
        Row(Modifier.widthIn(max=552.dp).fillMaxWidth().then(if(phone)Modifier.horizontalScroll(rememberScrollState()) else Modifier).selectableGroup(),
            horizontalArrangement=Arrangement.spacedBy(8.dp)){
            choices.forEach{(id,label)->
                val active=current==id
                val shape=RoundedCornerShape(50)
                Box((if(phone)Modifier.widthIn(min=if(choices.size==2)136.dp else 88.dp) else Modifier.weight(1f)).heightIn(min=48.dp).clip(shape)
                    .background(if(active)Color(0xff1e40af) else panel)
                    .border(1.dp,if(active)focusBlue else border,shape)
                    .selectable(active,role=Role.Tab){choose(id)}.padding(vertical=6.dp),
                    contentAlignment=Alignment.Center){
                    Text(label,modifier=if(phone)Modifier.padding(horizontal=10.dp) else Modifier,fontSize=16.sp,color=if(active)Color.White else Color(0xffced9ec),
                        fontWeight=if(active)FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
    }
}

