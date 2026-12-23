package dev.slate

import android.content.res.Configuration
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.*

internal fun narrowPortrait(width:Int,portrait:Boolean)=portrait && width in 1..480

@Composable internal fun phonePortrait():Boolean {
    val c=LocalConfiguration.current
    val pixels=androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.width
    val width=with(androidx.compose.ui.platform.LocalDensity.current){pixels.toDp().value.toInt()}
    return narrowPortrait(width,c.orientation==Configuration.ORIENTATION_PORTRAIT)
}

@Composable internal fun Modifier.screenScroll()=if(phonePortrait())
    verticalScroll(rememberScrollState()) else this

@Composable internal fun MediaProblem(m:Model,d:Detail,retry:()->Unit){
    val host=d.pending?.host
    val domain=d.pending?.let(::candidateDomain)
    if(domain==null){Problem(d.issue.ifBlank{"播放地址已失效"},retry);return}
    var ask by remember(host){mutableStateOf(false)}
    Column(Modifier.padding(12.dp)){
        Text("P05 · 新的播放来源\n$host")
        Primary("查看并授权播放来源"){ask=true}
        TextButton(onClick=retry){Text("重建连接并重试")}
    }
    if(ask)AlertDialog(onDismissRequest={ask=false},title={Text("信任此播放来源？")},
        text={Text("当前主机\n$host\n\n将允许 $domain 及其子域提供 HTTPS 播放清单和分片。对方可看到你的 IP。仅在确认来源可信时允许。授权保存在本机，可在设置中撤销。",
            Modifier.verticalScroll(rememberScrollState()))},
        confirmButton={TextButton(onClick={ask=false;m.setMedia(m.grants+domain)}){Text("允许并记住")}},
        dismissButton={TextButton(onClick={ask=false}){Text("取消")}})
}

@Composable internal fun portraitWindow()=
    LocalConfiguration.current.orientation==Configuration.ORIENTATION_PORTRAIT


internal fun compactGrid(phone:Boolean,availableDp:Float)=
    phone && availableDp>=264f

