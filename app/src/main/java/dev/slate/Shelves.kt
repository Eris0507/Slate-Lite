package dev.slate

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage

@Composable fun Favorite(m:Model,f:Film,kind:Shelf=Shelf.VIDEO){
    val rows by m.library.records.collectAsState()
    val saved=rows?.any{it.shelf==kind && it.film.id==f.id}==true
    OutlinedButton(enabled=rows!=null,onClick={
        if(saved)m.library.remove(kind,f.id) else m.library.store(kind,f)
    },shape=RoundedCornerShape(50),contentPadding=PaddingValues(horizontal=12.dp),modifier=Modifier.heightIn(min=48.dp)){
        val label=if(saved)"★ 已收藏" else "☆ 收藏"
        if(phonePortrait() && androidx.compose.ui.platform.LocalDensity.current.fontScale>1.3f)
            Text(if(saved)"★" else "☆",Modifier.clearAndSetSemantics{contentDescription=label},color=blue)
        else Text(label,color=blue)
    }
}

@Composable fun Shelves(m:Model,history:Boolean,open:(Film)->Unit,watch:(String,Long)->Unit,follow:(FilmLink)->Unit){
    var actors by rememberSaveable{mutableStateOf(false)}
    val kind=if(history)Shelf.HISTORY else if(actors)Shelf.ACTOR else Shelf.VIDEO
    val rows by m.library.records.collectAsState()
    val failed by m.library.failure.collectAsState()
    val entries=rows.orEmpty().filter{it.shelf==kind}
    var confirm by remember {mutableStateOf(false)}
    if(confirm)Confirm(if(history)"清空历史" else if(actors)"清空演员收藏" else "清空视频收藏",{confirm=false}){
        m.library.clear(kind);confirm=false
    }
    if(!history)HotHeader(if(actors)"actor" else "video",mapOf("video" to "收藏视频","actor" to "女优主页")){actors=it=="actor"}
    val phone=phonePortrait()
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
        Text(if(history)"保留最近 7 天 · 点击封面续播" else "仅保存在本机",Modifier.weight(1f),color=muted)
        if(entries.isNotEmpty())TextButton(onClick={confirm=true},modifier=if(phone)Modifier.heightIn(min=48.dp) else Modifier){Text("清空本栏")}
    }
    when{
        failed->Box(Modifier.screenScroll()){Problem("本地资料读写失败"){m.library.refresh()}}
        rows==null->LinearProgressIndicator()
        entries.isEmpty()->Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){
            Text(if(history)"暂无观看记录" else if(actors)"还没有收藏女优主页" else "还没有收藏视频",color=muted)
        }
        else->key(kind){
            BoxWithConstraints(Modifier.fillMaxSize()){
                LazyVerticalGrid(if(maxWidth>=640.dp)GridCells.Fixed(3) else if(phone && (history || androidx.compose.ui.platform.LocalDensity.current.fontScale>1.25f))GridCells.Fixed(1) else GridCells.Adaptive(180.dp),
                    horizontalArrangement=Arrangement.spacedBy(if(phone)12.dp else 16.dp),verticalArrangement=Arrangement.spacedBy(if(phone)12.dp else 16.dp),
                    contentPadding=PaddingValues(vertical=12.dp)){
                    items(entries,key={it.film.id}){entry->
                        val f=entry.film
                        Surface(shape=RoundedCornerShape(14.dp),color=panel,border=BorderStroke(1.dp,border)){
                            Column{
                                Column(Modifier.fillMaxWidth().clickable{
                                    when(kind){
                                        Shelf.ACTOR->follow(FilmLink("models",f.id,f.title,f.cover))
                                        Shelf.VIDEO->open(f)
                                        Shelf.HISTORY->watch(f.id,entry.resume(System.currentTimeMillis()))
                                    }
                                },horizontalAlignment=Alignment.CenterHorizontally){
                                    if(kind==Shelf.ACTOR){
                                        Box(Modifier.padding(top=16.dp).size(86.dp).clip(RoundedCornerShape(50)).background(border),contentAlignment=Alignment.Center){
                                            Portrait(m,f.cover)
                                        }
                                    }else Cover(m,f)
                                    if(history && f.duration>0)LinearProgressIndicator(progress={ (entry.position.toFloat()/f.duration).coerceIn(0f,1f) },modifier=Modifier.fillMaxWidth(),color=focusBlue)
                                    Text(f.title,Modifier.padding(12.dp),maxLines=2,overflow=TextOverflow.Ellipsis)
                                }
                                Row(Modifier.fillMaxWidth().padding(horizontal=8.dp),verticalAlignment=Alignment.CenterVertically){
                                    if(history)Text(if(finished(entry.position,f.duration))"已看完" else "看到 "+clock(entry.position),Modifier.weight(1f),color=blue)
                                    else Spacer(Modifier.weight(1f))
                                    TextButton(onClick={m.library.remove(kind,f.id)}){Text(if(history)"删除" else "取消收藏")}
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
