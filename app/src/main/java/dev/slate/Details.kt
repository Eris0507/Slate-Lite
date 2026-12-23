package dev.slate
import androidx.compose.ui.graphics.Color

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*

@Composable private fun RelatedTitle(n:Int){
    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
        Box(Modifier.size(4.dp,20.dp).background(focusBlue,RoundedCornerShape(50)))
        Text("相关推荐",style=MaterialTheme.typography.titleLarge)
        Text(n.toString(),Modifier.background(ink,RoundedCornerShape(50)).padding(horizontal=10.dp),color=blue)
    }
}
@Composable fun RelatedPanel(m:Model,d:Detail,open:(Film)->Unit,modifier:Modifier){
    Surface(modifier,shape=RoundedCornerShape(16.dp),color=panel,border=BorderStroke(1.dp,border)){
        Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
            RelatedTitle(d.related.size)
            if(d.related.isEmpty())Text("暂无相关推荐",color=muted)
            LazyColumn(verticalArrangement=Arrangement.spacedBy(10.dp)){
                items(d.related){film->
                    Surface(onClick={open(film)},shape=RoundedCornerShape(12.dp),color=ink){
                        Row(Modifier.fillMaxWidth().padding(8.dp),verticalAlignment=Alignment.CenterVertically,
                            horizontalArrangement=Arrangement.spacedBy(10.dp)){
                            Box(Modifier.fillMaxWidth(.44f).clip(RoundedCornerShape(8.dp))){Cover(m,film)}
                            Column(Modifier.weight(1f)){
                            Text(film.title,fontWeight=FontWeight.Medium,
                                lineHeight=22.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
                            FilmStats(film)
                            }
                        }
                    }
                }
            }
        }
    }
}
@Composable fun FilmGrid(m:Model,d:Detail,open:(Film)->Unit,top:@Composable ()->Unit){
    BoxWithConstraints(Modifier.fillMaxSize()){
    val dense=compactGrid(phonePortrait(),maxWidth.value)
    val gap=if(dense)8.dp else 16.dp
    LazyVerticalGrid(if(dense)GridCells.Fixed(2) else GridCells.Adaptive(220.dp),Modifier.fillMaxSize(),
        verticalArrangement=Arrangement.spacedBy(gap),horizontalArrangement=Arrangement.spacedBy(gap)){
        item(span={GridItemSpan(maxLineSpan)}){top()}
        if(d.related.isNotEmpty())item(span={GridItemSpan(maxLineSpan)}){RelatedTitle(d.related.size)}
        items(d.related){FeedTile(m,it,dense,open)}
    }
    }
}
@Composable fun Show(m:Model,id:String,p:Prefs,open:(Film)->Unit,back:()->Unit,follow:(FilmLink)->Unit){
    var started by rememberSaveable(id){mutableStateOf(false)}
    var start by rememberSaveable(id){mutableLongStateOf(0)}
    Load(m,id,back){d,refresh->
        val records by m.library.records.collectAsState()
        val at=records?.firstOrNull{it.shelf==Shelf.HISTORY && it.film.id==id}?.resume(System.currentTimeMillis())?:0L
        val landscape=!portraitWindow()
        var manual by rememberSaveable(id){mutableStateOf(false)}
        var dismissed by rememberSaveable(id,landscape){mutableStateOf(false)}
        val full=showFullscreen(manual,landscape,dismissed)
        val playing=started && d.stream.isNotBlank()
        FilmLayout(m,d,playing && full,open,back,follow,refresh){
            if(playing){
                VideoContent(m,id,start,p,back,d,refresh,full,manual){ expand ->
                    manual=expand
                    dismissed=!expand
                }
            }else{
                val available=d.stream.isNotBlank()
                val begin:()->Unit={start=at;started=true}
                Box(Modifier.fillMaxSize().clickable(enabled=available,onClick=begin),contentAlignment=Alignment.Center){
                    Cover(m,d.film,fill=true)
                    if(available)PadButton(Glyph.PLAY,64,true,click=begin)
                    if(available && at>0)Text("继续播放 · "+clock(at),
                        Modifier.align(Alignment.BottomStart).padding(12.dp).background(ink,RoundedCornerShape(50)).padding(horizontal=12.dp,vertical=6.dp),color=blue)
                }
            }
        }
    }
}
@Composable fun FilmLayout(m:Model,d:Detail,full:Boolean,open:(Film)->Unit,back:()->Unit,
    follow:(FilmLink)->Unit,refresh:()->Unit,media:@Composable ()->Unit){
    val scroll=rememberScrollState()
    val info:@Composable ()->Unit={
        Column(verticalArrangement=Arrangement.spacedBy(12.dp)){
            FilmInfo(m,d,follow)
            if(d.stream.isBlank())MediaProblem(m,d,refresh)
        }
    }
    val phone=phonePortrait()
    Column(Modifier.fillMaxSize().then(if(full)Modifier else Modifier.safeDrawingPadding().padding(horizontal=if(phone)10.dp else if(portraitWindow())16.dp else 20.dp).padding(bottom=16.dp))){
        if(!full)Row(Modifier.fillMaxWidth().heightIn(min=56.dp),verticalAlignment=Alignment.CenterVertically){
            TextButton(onClick=back){Text("‹  返回")}
            Text("影片详情",Modifier.weight(1f).padding(start=if(phone)2.dp else 12.dp),maxLines=if(phone)2 else Int.MAX_VALUE,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.titleLarge)
            Favorite(m,d.film)
        }
        BoxWithConstraints(Modifier.fillMaxSize()){
            val split=!full && maxWidth>=800.dp && maxWidth>maxHeight
            val side=if(split)(maxWidth*.32f).coerceIn(280.dp,420.dp) else 0.dp
            val width=if(split)maxWidth-side-16.dp else maxWidth
            val height=if(full)maxHeight else if(phone) minOf((width*9f/16f).coerceAtLeast(184.dp),maxHeight) else minOf(width*9f/16f,maxHeight*(if(split).65f else .50f))
            // Keep the same surface mounted when entering or leaving fullscreen.
            Box(Modifier.size(width,height).then(if(full)Modifier else Modifier.clip(RoundedCornerShape(16.dp)))){
                media()
            }
            if(!full){
                Box(Modifier.width(width).fillMaxHeight().padding(top=height+12.dp)){
                    if(split)Column(Modifier.verticalScroll(scroll)){info()}
                    else FilmGrid(m,d,open,info)
                }
                if(split)RelatedPanel(m,d,open,Modifier.align(Alignment.TopEnd).width(side).fillMaxHeight())
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable fun MetadataPanel(m:Model,d:Detail,follow:(FilmLink)->Unit,embedded:Boolean=false){
    if(d.links.isEmpty() && d.published.isBlank())return
    Surface(Modifier.fillMaxWidth(),shape=RoundedCornerShape(14.dp),color=panel,border=if(embedded)null else BorderStroke(1.dp,border)){
        Column(Modifier.padding(horizontal=if(embedded)10.dp else 16.dp,vertical=if(embedded)4.dp else 12.dp),verticalArrangement=Arrangement.spacedBy(if(embedded)2.dp else 8.dp)){
            val actors=d.links.filter{it.type=="models"}
            val tags=d.links.filterNot{it.type=="models"}
            if(actors.isNotEmpty() || d.published.isNotBlank()){
                FlowRow(horizontalArrangement=Arrangement.spacedBy(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                    actors.forEach { actor->
                        TextButton(onClick={follow(actor)},shape=RoundedCornerShape(50),modifier=Modifier.heightIn(min=48.dp)){
                            Box(Modifier.size(32.dp).clip(RoundedCornerShape(50)).background(border),contentAlignment=Alignment.Center){
                                Portrait(m,m.profiles[actor.key]?.avatar.orEmpty(),actor.avatar)
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(m.profiles[actor.key]?.label.orEmpty().ifBlank{actor.label}+"  ›",maxLines=if(phonePortrait())2 else Int.MAX_VALUE,overflow=TextOverflow.Ellipsis,color=blue,fontWeight=FontWeight.SemiBold)
                        }
                    }
                    if(d.published.isNotBlank()) Box(Modifier.heightIn(min=if(actors.isEmpty())28.dp else 48.dp),contentAlignment=Alignment.CenterStart){
                        Text("发布于 "+d.published,color=muted,style=MaterialTheme.typography.bodyMedium)
                    }
                }
                if(!embedded && tags.isNotEmpty())HorizontalDivider(color=border)
            }
            FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                tags.forEach { item->
                    val category=item.type=="categories"
                    Surface(onClick={follow(item)},shape=RoundedCornerShape(50),color=if(category)Color(0xff1e3a70) else Color(0xff202d42),
                        border=BorderStroke(1.dp,border),modifier=Modifier.heightIn(min=48.dp)){
                        Box(Modifier.padding(horizontal=if(embedded)9.dp else 14.dp,vertical=8.dp),contentAlignment=Alignment.Center){
                            Text((if(embedded)"" else if(category)"// " else "# ")+item.label,fontSize=if(embedded)14.sp else androidx.compose.ui.unit.TextUnit.Unspecified,maxLines=if(phonePortrait())2 else Int.MAX_VALUE,overflow=TextOverflow.Ellipsis,color=if(category)Color.White else blue)
                        }
                    }
                }
            }
        }
    }
}



@Composable fun FilmInfo(m:Model,d:Detail,follow:(FilmLink)->Unit){
    val film=d.film
        var expanded by rememberSaveable(film.id){mutableStateOf(false)}
        var clipped by remember(film.id){mutableStateOf(false)}
        Surface(Modifier.fillMaxWidth(),shape=RoundedCornerShape(16.dp),color=panel,border=BorderStroke(1.dp,border)){
            Column(Modifier.padding(vertical=8.dp)){
                Row(Modifier.fillMaxWidth().padding(start=14.dp,end=6.dp),verticalAlignment=Alignment.CenterVertically){
                    Text(film.title,Modifier.weight(1f),fontSize=18.sp,lineHeight=25.sp,fontWeight=FontWeight.SemiBold,
                        maxLines=if(expanded)Int.MAX_VALUE else 2,overflow=TextOverflow.Ellipsis,
                        onTextLayout={if(!expanded)clipped=it.hasVisualOverflow})
                    if(clipped || expanded || film.description.isNotBlank() || film.category.isNotBlank())
                        TextButton(onClick={expanded=!expanded},modifier=Modifier.heightIn(min=48.dp)){Text(if(expanded)"收起" else "展开")}
                }
                if(expanded){
                    if(film.description.isNotBlank())Text(film.description,Modifier.padding(horizontal=14.dp,vertical=6.dp),color=muted,lineHeight=24.sp)
                    if(film.category.isNotBlank())Text(film.category,Modifier.padding(horizontal=14.dp),color=blue)
                }
                MetadataPanel(m,d,follow,embedded=true)
            }
        }
}


