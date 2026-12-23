package dev.slate

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.*

@Composable private fun Section(title:String,body:@Composable ColumnScope.()->Unit){
    Surface(Modifier.fillMaxWidth(),color=panel,shape=RoundedCornerShape(20.dp),border=BorderStroke(1.dp,border)){
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)){
                Box(Modifier.size(4.dp,18.dp).background(focusBlue,RoundedCornerShape(4.dp)))
                Text(title,style=MaterialTheme.typography.titleLarge)
            }
            HorizontalDivider(color=border)
            body()
        }
    }
}
@Composable private fun Choice(title:String,values:List<Int>,current:Int,suffix:String,change:(Int)->Unit){
    Text(title,color=muted)
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
        values.forEach{n->
            FilterChip(n==current,{change(n)},label={Text("$n$suffix")},modifier=Modifier.heightIn(min=48.dp))
        }
    }
}
@Composable private fun ToggleRow(label:String,value:Boolean,update:(Boolean)->Unit){
    Row(Modifier.fillMaxWidth().heightIn(min=48.dp),verticalAlignment=Alignment.CenterVertically){
        Text(label,Modifier.weight(1f))
        Switch(value,update)
    }
}
@Composable private fun Fold(label:String,summary:String,body:@Composable ColumnScope.()->Unit){
    var open by androidx.compose.runtime.saveable.rememberSaveable{mutableStateOf(false)}
    Row(Modifier.fillMaxWidth().heightIn(min=60.dp).clickable{open=!open}.padding(vertical=6.dp),
        verticalAlignment=Alignment.CenterVertically){
        Column(Modifier.weight(1f)){
            Text(label,style=MaterialTheme.typography.titleMedium)
            Text(summary,color=muted,style=MaterialTheme.typography.bodySmall)
        }
        Text(if(open)"收起" else "展开",color=blue,modifier=Modifier.padding(start=8.dp))
    }
    if(open)Column(Modifier.fillMaxWidth().padding(bottom=8.dp),verticalArrangement=Arrangement.spacedBy(8.dp),content=body)
}
@Composable private fun GestureSettings(c:ControlPrefs){
    val g=c.gestures
    Choice("双击快退与快进",listOf(5,10,15,30),g.seconds," 秒"){c.saveGestures(g.copy(seconds=it))}
    Text("长按临时倍速 · 松手恢复原速",color=muted)
    Strip{listOf(15,20,30,40).forEach{rate->
        FilterChip(rate==g.rate,{c.saveGestures(g.copy(rate=rate))},{Text("${rate/10f}×")},modifier=Modifier.heightIn(min=48.dp))
    }}
    ToggleRow("左侧滑动调亮度",g.light){c.saveGestures(g.copy(light=it))}
    ToggleRow("右侧滑动调音量",g.sound){c.saveGestures(g.copy(sound=it))}
    ToggleRow("中间双击播放或暂停",g.pause){c.saveGestures(g.copy(pause=it))}
    ToggleRow("双指缩放",g.zoom){c.saveGestures(g.copy(zoom=it))}
    ToggleRow("中间下滑退出全屏",g.exit){c.saveGestures(g.copy(exit=it))}
    TextButton(onClick={c.saveGestures(Gestures())}){Text("恢复默认手势")}
}
@Composable fun Options(m:Model,p:Prefs,clear:()->Unit){
    val activity=androidx.activity.compose.LocalActivity.current as MainActivity
    val c=m.controls
    val playback:@Composable ()->Unit={
        Section("播放器"){
            Fold("默认播放参数","${p.speed}×  ·  "+(if(p.quality==0)"自动清晰度" else "${p.quality}p")+"  ·  ${c.timeout} 秒隐藏"){
            Text("默认倍速")
            Choose("1.0 ×",if(p.speed==1f)"" else p.speed.toString(),speeds){m.pref(p.copy(speed=it.toFloatOrNull()?:1f))}
            Text("默认清晰度 · 来源缺少时自动选择",color=muted)
            Choose("自动",if(p.quality==0)"" else p.quality.toString(),listOf("360","480","720","1080","2160")){m.pref(p.copy(quality=it.toIntOrNull()?:0))}
            Choice("控制栏自动隐藏",listOf(2,4,6,10),c.timeout,"秒"){c.timeout=it}
             }
            HorizontalDivider(color=border)
            Fold("播放手势","双击 ${c.gestures.seconds} 秒  ·  长按 ${c.gestures.rate/10f}×"){
            GestureSettings(c)
            TextButton(onClick={m.pref(p.copy(guide=true))}){Text("下次播放显示手势引导")}}
        }
    }
    val other:@Composable ()->Unit={
        Section("网络与隐私"){
            Fold("网络连接","重建连接与管理播放来源"){
            OutlinedButton(onClick={activity.returnViaHome()}){Text("重建网络连接并重新打开")}
            Text("将短暂返回桌面后重新进入热门页。",color=muted)
            if(m.grants.isNotEmpty())Text("已授权播放来源")
            m.grants.sorted().forEach{root->
                Row(verticalAlignment=Alignment.CenterVertically){
                    Text(root,Modifier.weight(1f))
                    TextButton(onClick={m.setMedia(m.grants-root)}){Text("撤销")}
                }
            }
            }
            Fold("隐私与数据","隐私政策与本机数据管理"){
            var show by remember{mutableStateOf(false)}
            TextButton(onClick={show=!show}){Text(if(show)"收起隐私政策" else "查看隐私政策")}
            if(show)Text(privacy,color=muted)
            TextButton(onClick=clear){Text("清除本地数据",color=Color(0xffffb4ab))}}
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()){
        val holder=androidx.compose.runtime.saveable.rememberSaveableStateHolder()
        val gap=Arrangement.spacedBy(14.dp)
        if(maxWidth>=680.dp && maxWidth>maxHeight){
            Row(Modifier.fillMaxSize(),horizontalArrangement=gap){
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom=16.dp),verticalArrangement=gap){holder.SaveableStateProvider("player"){playback()}}
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom=16.dp),verticalArrangement=gap){holder.SaveableStateProvider("rest"){other()}}
            }
        }else Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom=16.dp),verticalArrangement=gap){
            holder.SaveableStateProvider("player"){playback()}
            holder.SaveableStateProvider("rest"){other()}
        }
    }
}




