package dev.slate

import android.app.Application
import android.os.Bundle
import androidx.core.content.edit
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.lifecycle.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.*
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.request.CachePolicy
import kotlinx.coroutines.*

class Model(app:Application):AndroidViewModel(app){
    private val mediaPrefs=app.getSharedPreferences("media_domains",0)
    var grants by mutableStateOf(mediaPrefs.getStringSet("roots",emptySet()).orEmpty().toSet())
        private set
    fun setMedia(value:Set<String>){
        grants=value
        mediaPrefs.edit { putStringSet("roots",value) }
    }
    internal val searches=Searches(app)
    val knownTags=mutableStateMapOf<String,Set<String>>()
    fun indexLinks(detail:Detail){
        val id=detail.film.id
        if(knownTags.size>=300 && id !in knownTags)knownTags.remove(knownTags.keys.first())
        knownTags[id]=detail.links.filter{it.type=="tags"}.map{it.key}.toSet()
        detail.links.filter{it.type=="models" && it.label.isNotBlank()}.forEach{if(it.key !in profiles)profiles[it.key]=it}
    }
    val library=Library.get(app)
    val profiles=mutableStateMapOf<String,FilmLink>()
    val portraits=android.util.LruCache<String,String>(48)
    val pages=mutableMapOf<Int,Pair<Filter,Page>>()
    var source:ContentRepository=JableContentSource(BuildConfig.ENDPOINT)
        private set
    var epoch=0
        private set
    fun restartSession(){
        reconnect()
        pages.clear()
        source=JableContentSource(BuildConfig.ENDPOINT)
        epoch++
    }
    val controls=ControlPrefs(app)
    val settings:SettingsRepository=Settings(app)
    private fun loader(app:Application)=ImageLoader.Builder(app).okHttpClient(http).diskCachePolicy(CachePolicy.DISABLED)
        .memoryCachePolicy(CachePolicy.DISABLED).build()
    var images by mutableStateOf(loader(app))
        private set
    fun reconnect(){
        renewConnections()
        images=loader(getApplication())
    }
    fun runJob(action:suspend ()->Unit){ viewModelScope.launch { action() } }
    fun pref(p:Prefs)=runJob { settings.set(p) }
}
class MainActivity:ComponentActivity(){
    private val model by viewModels<Model>()
    private var restarting=false
    fun returnViaHome(){
        if(restarting || isFinishing || isDestroyed)return
        restarting=true
        model.restartSession()
        val ownTask=runCatching { getSystemService(android.app.ActivityManager::class.java).appTasks.firstOrNull{it.taskInfo?.baseIntent?.component==componentName} }.getOrNull()
        val home=android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_HOME)
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        val sent=ownTask!=null && runCatching{startActivity(home)}.isSuccess
        android.os.Handler(mainLooper).postDelayed({
            if(!isDestroyed && !isFinishing){
                if(sent && !hasWindowFocus()){
                    runCatching{ownTask?.moveToFront()}
                }
                recreate()
            }
        },if(sent)500L else 0L)
    }
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(androidx.activity.SystemBarStyle.dark(0),androidx.activity.SystemBarStyle.dark(0))
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        setContent { Slate(model) }
    }
}
val panel=Color(0xff151f32)
val blue=Color(0xff93c5fd)
val focusBlue=Color(0xff3b82f6)
val border=Color(0xff334155)
val ink=Color(0xff0f172a)
val muted=Color(0xffb1bfd2)
val smallShape=RoundedCornerShape(8.dp)
val privacy="""仅限已满 18 岁、达到所在地法定年龄且获授权的用户。请确认所在地允许访问成人内容，且你获准通过本应用读取页面及在线播放。本应用与 Jable 无官方隶属关系。

搜索词、筛选与所选 ID 会发送给 Jable 网站。播放时可能连接Jable、mushroomtrack.com、cdnlab.live、alonestreaming.com 和你授权的媒体节点。请求封面和视频时服务方可获得 IP 等连接信息。偏好、收藏和播放位置仅存本机，历史自最后观看起保留 7 天，收藏保留至主动删除。打开列表时会向来源请求封面。可在设置清除本地数据。不下载视频。最近 20 个搜索词保存在本机。"""
@Composable fun Slate(m:Model){
    val inter=remember { FontFamily(Font(R.font.inter)) }
    fun style(size:Int,w:FontWeight)=TextStyle(color=Color.Unspecified,fontFamily=inter,fontWeight=w,fontSize=size.sp,lineHeight=(size*1.65).sp)
    val body=style(16,FontWeight.Normal)
    MaterialTheme(colorScheme=darkColorScheme(primary=blue,onPrimary=ink,background=Color(0xff0b1120),surface=panel,
        surfaceContainer=panel,surfaceContainerHigh=Color(0xff202d42),surfaceContainerHighest=Color(0xff25344c),
        surfaceContainerLow=Color(0xff111b2d),surfaceVariant=Color(0xff243248),outline=Color(0xff8293ac),
        onBackground=Color(0xfff1f5f9),onSurface=Color(0xfff1f5f9),onSurfaceVariant=muted,outlineVariant=border,secondaryContainer=Color(0xff1e3a70),
        onSecondaryContainer=Color.White,secondary=blue,tertiary=blue),
        shapes=Shapes(small=smallShape,medium=RoundedCornerShape(12.dp),large=RoundedCornerShape(16.dp),extraLarge=smallShape),
        typography=Typography(bodyLarge=body,bodyMedium=body,bodySmall=body,labelLarge=style(16,FontWeight.Medium),
            titleLarge=style(20,FontWeight.SemiBold),headlineMedium=style(30,FontWeight.Bold),headlineLarge=style(36,FontWeight.Bold))){
        val a=androidx.activity.compose.LocalActivity.current as MainActivity
        var accepted by rememberSaveable { mutableStateOf(false) }
        val prefs by m.settings.prefs.collectAsStateWithLifecycle(null)
        Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background){
            if(!accepted) Box(contentAlignment=Alignment.Center,modifier=Modifier.safeDrawingPadding()){
                Column(Modifier.widthIn(max=560.dp).verticalScroll(rememberScrollState()).padding(32.dp),verticalArrangement=Arrangement.spacedBy(24.dp)){
                    Text("澄映 Lite    /    18+",style=MaterialTheme.typography.headlineLarge)
                    Text("年龄确认与隐私政策",style=MaterialTheme.typography.titleLarge)
                    Text(privacy)
                    Button(onClick={accepted=true}){Text("已满 18 岁并确认符合条件")}
                    TextButton(onClick={a.finish()}){Text("退出")}
                }
            } else prefs?.let { p->
                key(m.epoch){
                val nav=rememberNavController()
                val open:(Film)->Unit={nav.navigate("detail/${it.id}")}
                val follow:(FilmLink)->Unit={link->
                    if(link.type=="models")m.portraits.put(link.key,link.avatar)
                    nav.navigate("collection/${link.type}/${android.net.Uri.encode(link.key)}?name=${android.net.Uri.encode(link.label)}")
                }
                NavHost(nav,startDestination="browse"){
                    composable("browse",popEnterTransition={if(initialState.destination.route=="play/{id}/{pos}" || initialState.destination.route=="detail/{id}") androidx.compose.animation.EnterTransition.None else null}){ Browse(m,p,open,follow,{id,at->nav.navigate("play/$id/$at")}){accepted=false} }
                    composable("detail/{id}",popExitTransition={androidx.compose.animation.ExitTransition.None},popEnterTransition={if(initialState.destination.route=="play/{id}/{pos}" || initialState.destination.route=="detail/{id}") androidx.compose.animation.EnterTransition.None else null}){ entry->
                        val id=entry.arguments!!.getString("id")!!
                        Show(m,id,p,open,{nav.popBackStack()},follow)
                    }
                    composable("collection/{kind}/{key}?name={name}",popEnterTransition={if(initialState.destination.route=="play/{id}/{pos}" || initialState.destination.route=="detail/{id}") androidx.compose.animation.EnterTransition.None else null}) { entry->
                        val args=entry.arguments!!
                        val kind=args.getString("kind")!!
                        val key=args.getString("key")!!
                        val name=args.getString("name")?:key
                        if(kind=="models") ActorPage(m,key,name,open){nav.popBackStack()} else
                        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal=20.dp)){
                            Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.heightIn(min=56.dp)){
                                TextButton(onClick={nav.popBackStack()}){Text("‹  返回")}
                                Text("标签选片 · $name",maxLines=if(phonePortrait())2 else Int.MAX_VALUE,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.titleLarge)
                            }
                            Catalog(m,6,Filter("linked_$kind",tag=key),open)
                        }
                    }
                    composable("play/{id}/{pos}",popExitTransition={androidx.compose.animation.ExitTransition.None}){ entry->
                        val id=entry.arguments!!.getString("id")!!
                        val pos=entry.arguments!!.getString("pos")!!.toLong()
                        val saved by m.library.records.collectAsState()
                        val failed by m.library.failure.collectAsState()
                        val resume=saved?.firstOrNull{it.shelf==Shelf.HISTORY && it.film.id==id}?.resume(System.currentTimeMillis())?:pos
                        if(saved!=null || failed)PlayerScreen(m,id,resume,p,{nav.popBackStack()},{nav.popBackStack();open(it)},follow)
                    }
                }
                }
            }
        }
    }
}
@Composable fun Primary(label:String,click:()->Unit){
    Button(onClick=click,colors=ButtonDefaults.buttonColors(containerColor=Color(0xff1e40af),contentColor=Color.White),shape=smallShape,modifier=Modifier.heightIn(min=48.dp)){ Text(label) }
}
@Composable fun Strip(content:@Composable RowScope.()->Unit){
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),verticalAlignment=Alignment.CenterVertically,
        horizontalArrangement=Arrangement.spacedBy(8.dp),content=content)
}
@Composable fun Choose(label:String,value:String,options:List<String>,names:Map<String,String> = emptyMap(),select:(String)->Unit){
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick={expanded=true},shape=RoundedCornerShape(16.dp),modifier=Modifier.heightIn(min=48.dp)){
            Text((names[value]?:value).ifBlank {label}+" ▾",modifier=if(phonePortrait())Modifier.widthIn(max=180.dp) else Modifier,maxLines=if(phonePortrait())1 else Int.MAX_VALUE,overflow=TextOverflow.Ellipsis)
        }
        DropdownMenu(expanded,{expanded=false},shape=RoundedCornerShape(18.dp),containerColor=panel,border=BorderStroke(1.dp,border)){
            (listOf("")+options).distinct().forEach { v->
                DropdownMenuItem(modifier=Modifier.padding(horizontal=8.dp,vertical=2.dp).clip(RoundedCornerShape(12.dp)).background(if(v==value)Color(0xff1e40af) else Color.Transparent),text={Text(maxLines=if(phonePortrait())3 else Int.MAX_VALUE,overflow=TextOverflow.Ellipsis,text=(if(v==value)"✓ " else "")+(names[v]?:v).ifBlank{label})},onClick={expanded=false;select(v)})
            }
        }
    }
}
val sections=listOf("热门","历史","收藏","标签","搜索","设置")
@Composable fun Browse(m:Model,p:Prefs,open:(Film)->Unit,follow:(FilmLink)->Unit,watch:(String,Long)->Unit,reset:()->Unit){
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val holder=rememberSaveableStateHolder()
    val phone=phonePortrait()
    val portrait=androidx.compose.ui.platform.LocalConfiguration.current.orientation==android.content.res.Configuration.ORIENTATION_PORTRAIT
    val wide=currentWindowAdaptiveInfo().windowSizeClass.windowWidthSizeClass == androidx.window.core.layout.WindowWidthSizeClass.EXPANDED
    Row(Modifier.safeDrawingPadding().then(if(phone)Modifier.imePadding() else Modifier).fillMaxSize()){
        if(wide && !portrait) Surface(
            modifier=Modifier.align(Alignment.CenterVertically).padding(start=16.dp,top=16.dp,bottom=16.dp).width(120.dp),
            shape=RoundedCornerShape(24.dp),color=panel,border=BorderStroke(1.dp,border)
        ){
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal=8.dp,vertical=16.dp).selectableGroup(),
                horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text("澄映",Modifier.padding(vertical=8.dp),style=MaterialTheme.typography.titleLarge,color=blue)
                sections.forEachIndexed { i,s->
                    val active=i==selected
                    Box(Modifier.fillMaxWidth().heightIn(min=52.dp).clip(RoundedCornerShape(50))
                        .background(if(active)Color(0xff1e40af) else Color.Transparent)
                        .selectable(active,role=Role.Tab){selected=i}.padding(8.dp),contentAlignment=Alignment.Center){
                        Text(s,color=if(active)Color.White else muted,fontWeight=if(active)FontWeight.Bold else FontWeight.Medium)
                    }
                }
            }
        }
        Column(Modifier.weight(1f).fillMaxHeight(),horizontalAlignment=Alignment.CenterHorizontally){
            Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal=if(wide)32.dp else if(phone)12.dp else 16.dp)){
            if(!portrait && !wide) Strip { sections.forEachIndexed { i,s->
                FilterChip(selected==i,{selected=i},modifier=if(phone)Modifier.heightIn(min=48.dp) else Modifier,label={Text(s)},shape=RoundedCornerShape(50))
            } }
            if(selected!=0 && selected!=3 && !(phone && selected==4)) Text(sections[selected],Modifier.padding(vertical=8.dp),style=MaterialTheme.typography.headlineMedium)
            holder.SaveableStateProvider(selected){
                when(selected){

                    1,2->Shelves(m,selected==1,open,watch,follow)
                    5->Preferences(m,p,reset)
                    else->Catalog(m,selected,open=open)
                }
            }
            }
            if(portrait && WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current)==0)
                PortraitDock(selected){selected=it}
        }
    }
}
@Composable fun Cover(m:Model,f:Film,fill:Boolean=false,dense:Boolean=false){
    Box((if(fill)Modifier.fillMaxSize() else Modifier.fillMaxWidth().aspectRatio(16/9f)).background(Color(0xff25344c)),contentAlignment=Alignment.Center){
        Text("封面",color=muted)
        if(f.cover.isNotEmpty()) AsyncImage(f.cover,null,m.images,Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
        if(f.duration>0) Text(clock(f.duration),Modifier.align(Alignment.BottomEnd).padding(if(dense)4.dp else 8.dp).background(ink,if(dense)RoundedCornerShape(5.dp) else smallShape).padding(horizontal=4.dp,vertical=if(dense)1.dp else 4.dp),color=Color.White,fontSize=if(dense)11.sp else TextUnit.Unspecified,lineHeight=if(dense)15.sp else TextUnit.Unspecified)
    }
}
@Composable fun Tile(m:Model,f:Film,open:(Film)->Unit)=FeedTile(m,f,false,open)
@Composable internal fun FeedTile(m:Model,f:Film,dense:Boolean,open:(Film)->Unit){
    val source=remember { MutableInteractionSource() }
    val press by source.collectIsPressedAsState()
    val hover by source.collectIsHoveredAsState()
    val focus by source.collectIsFocusedAsState()
    val scale by animateFloatAsState(if(press) .98f else 1f,tween(150,easing=LinearOutSlowInEasing),label="按压")
    Card(onClick={open(f)},interactionSource=source,modifier=Modifier.scale(scale).offset { IntOffset(0,if(hover)(-2).dp.roundToPx() else 0) },
        border=BorderStroke(if(focus)2.dp else 1.dp,if(focus)focusBlue else border),
        colors=CardDefaults.cardColors(containerColor=panel),elevation=CardDefaults.cardElevation(1.dp)){
        Cover(m,f,dense=dense)
        Column(Modifier.fillMaxWidth().padding(if(dense)7.dp else 12.dp),verticalArrangement=Arrangement.spacedBy(if(dense)3.dp else 6.dp)){
            Text(f.title,minLines=2,maxLines=2,fontSize=if(dense)13.sp else TextUnit.Unspecified,lineHeight=if(dense)17.sp else 22.sp,overflow=TextOverflow.Ellipsis,fontWeight=FontWeight.SemiBold)
            FilmStats(f,dense)
        }
    }
}
@Composable fun Problem(msg:String,retry:()->Unit){
    Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){Text(msg);Primary("重建连接并重试",retry)}
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun Catalog(m:Model,index:Int,linked:Filter?=null,open:(Film)->Unit){
    var tag by rememberSaveable{ mutableStateOf(if(index==3)initialTag else "") }
    var query by rememberSaveable { mutableStateOf("") }
    var cat by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable(tag) { mutableStateOf(if(linked?.section=="models") "最近更新" else "") }
    var date by rememberSaveable { mutableStateOf(if(index==0)"week" else "") }
    var length by rememberSaveable { mutableStateOf("") }
    var resolution by rememberSaveable { mutableStateOf("") }
    val filter=linked?.copy(sort=sort)?:Filter(listOf("popular","home","latest","tags","search")[index],query,cat,sort,date,length,resolution,tag)
    var page by remember { mutableStateOf(m.pages[index]?.takeIf{it.first==filter}?.second ?: Page(emptyList())) }
    var cursor by remember { mutableStateOf("") }
    var retry by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    val grid=rememberLazyGridState()
    var previous by remember { mutableStateOf(filter) }
    var orderBy by rememberSaveable{mutableStateOf("")}
    var minutes by rememberSaveable{mutableStateOf("")}
    var selected by rememberSaveable{mutableStateOf<List<String>>(emptyList())}
    val refined=index==4 && (orderBy!="" || minutes!="" || selected.isNotEmpty())
    val shown=if(refined)refine(page.items,orderBy,minutes,selected,m.knownTags) else page.items
    val nearEnd by remember(grid){derivedStateOf {
        val layout=grid.layoutInfo
        val last=layout.visibleItemsInfo.lastOrNull()?.index?:-1
        last>=0 && last>=layout.totalItemsCount-7
    }}
    LaunchedEffect(nearEnd,page.next,busy,error,filter,refined){
        if(!refined && nearEnd && !busy && error.isBlank() && page.next.isNotBlank() && cursor!=page.next && filter==previous){
            cursor=page.next
        }
    }
    LaunchedEffect(filter,cursor,retry){
        if(retry==0 && cursor.isEmpty() && m.pages[index]?.first==filter && previous==filter && page==m.pages[index]?.second){busy=false;return@LaunchedEffect}
        if(filter!=previous){
            previous=filter
            grid.scrollToItem(0)
            page=if(index==3)Page(emptyList()) else page.copy(items=emptyList(),next="",countText="")
            if(cursor!=""){ cursor="";return@LaunchedEffect }
        }
        busy=true;error=""
        if(index==4) delay(350)
        try {
            val fetched=m.source.list(filter,cursor)
            if(index==4 && cursor.isBlank())m.searches.add(query)
            fetched.actor?.takeIf{filter.section=="models" && it.key==filter.tag}?.let{
                val old=m.profiles[it.key]
                m.profiles[it.key]=it.copy(label=it.label.ifBlank{old?.label.orEmpty()},avatar=it.avatar.ifBlank{old?.avatar.orEmpty()})
            }
            val result=fetched.copy(categories=(page.categories+fetched.categories).distinct(),names=page.names+fetched.names)
            page=if(cursor.isEmpty()) result else appendPage(page,result,cursor)
            m.pages[index]=filter to page
        }catch(e:CancellationException){throw e}
        catch(e:Exception){error="列表请求 · "+reason(e);if(cursor.isEmpty())grid.scrollToItem(0)}
        busy=false
    }
    if(index==4){
        val scope=rememberCoroutineScope()
        val input=remember { MutableInteractionSource() }
        val focused by input.collectIsFocusedAsState()
        OutlinedTextField(query,{query=it},Modifier.fillMaxWidth().then(if(focused) Modifier.border(2.dp,focusBlue,RoundedCornerShape(12.dp)) else Modifier).padding(4.dp),
            interactionSource=input,label={Text("搜索影片")},singleLine=true,shape=smallShape,
            trailingIcon={if(phonePortrait()) IconButton(onClick={query=""},modifier=Modifier.semantics{contentDescription="清除搜索"}){Text("×")} else TextButton(onClick={query=""}){Text("清除")}})
        SearchTools(m,page.items,query,{query=it},orderBy,minutes,selected){o,l,t->
            orderBy=o;minutes=l;selected=ArrayList(t);scope.launch{grid.scrollToItem(0)}
        }
    }
    if(linked?.section=="models") HotHeader(sort,actorOrders){next->
        if(sort!=next){page=Page(emptyList());error="";busy=true;cursor="";sort=next}
    } else if(index==0) HotHeader(date){next->
        if(date!=next){page=Page(emptyList());error="";busy=true;cursor="";date=next}
    } else if(index==3) TagBar(tag,{id->
        if(id!=tag){page=Page(emptyList());error="";busy=true;cursor="";tag=id}
    },sort,page.sorts){sort=it} else if(index!=4)Strip {
        if(index!=3 && page.categories.isNotEmpty()) Choose("全部分类",cat,page.categories,page.names){cat=it}
        if(page.dates.isNotEmpty()) Choose("全部日期",date,page.dates){date=it}
        if(page.lengths.isNotEmpty()) Choose("全部时长",length,page.lengths){length=it}
        if(page.qualities.isNotEmpty()) Choose("全部清晰度",resolution,page.qualities){resolution=it}
        if(page.sorts.isNotEmpty()) Choose("默认排序",sort,page.sorts){sort=it}
    }
    PullToRefreshBox(busy && cursor.isBlank() && page.items.isNotEmpty(),{cursor="";retry++},Modifier.fillMaxSize()){
        BoxWithConstraints(Modifier.fillMaxSize()){
        val phoneGrid=phonePortrait()
        val actorPortrait=linked?.section=="models" && portraitWindow()
        val dense=compactGrid(phoneGrid,maxWidth.value)
        val gap=if(dense)8.dp else if(phoneGrid || actorPortrait)12.dp else 16.dp
        LazyVerticalGrid(if(dense) GridCells.Fixed(2) else if(actorPortrait && maxWidth>=400.dp && maxWidth<720.dp) GridCells.Fixed(if(androidx.compose.ui.platform.LocalDensity.current.fontScale>1.4f)1 else 2) else if(maxWidth>=640.dp) GridCells.Fixed(3) else if(phoneGrid && androidx.compose.ui.platform.LocalDensity.current.fontScale>1.25f) GridCells.Fixed(1) else GridCells.Adaptive(192.dp),Modifier.fillMaxSize(),state=grid,
            horizontalArrangement=Arrangement.spacedBy(gap),verticalArrangement=Arrangement.spacedBy(gap),contentPadding=PaddingValues(top=if(dense)6.dp else if(index==0)12.dp else 16.dp,bottom=16.dp)){
            if(error.isNotEmpty() && cursor.isEmpty()) item(span={GridItemSpan(maxLineSpan)}){Problem(error){m.reconnect();retry++}}
            if(page.notice.isNotEmpty()) item(span={GridItemSpan(maxLineSpan)}){ Text(page.notice,color=muted) }
            items(shown,key={it.id}){FeedTile(m,it,dense,open)}
            if(busy && page.items.isEmpty()) items(6){Box(Modifier.fillMaxWidth().aspectRatio(1.4f).background(border,RoundedCornerShape(12.dp)))}
            item(span={GridItemSpan(maxLineSpan)}){
                when{
                    error.isNotEmpty() && cursor.isNotEmpty()->Problem(error){m.reconnect();retry++}
                    error.isNotEmpty()->Unit
                    busy->LinearProgressIndicator()
                    refined && page.next.isNotEmpty()->TextButton(onClick={cursor=page.next}){Text("已匹配 ${shown.size} 部 · 加载下一页")}
                    shown.isEmpty()->Text("没有匹配的影片")
                    page.next.isNotEmpty()->Spacer(Modifier.height(12.dp))
                    else->Text("已显示全部影片",color=muted)
                }
            }
        }
    }
}

}
@Composable fun Confirm(action:String,close:()->Unit,yes:()->Unit){
    AlertDialog(onDismissRequest=close,title={Text("确认$action？")},text={Text("操作无法撤销。")},
        confirmButton={TextButton(onClick={close();yes()}){Text("确认清除")}},
        dismissButton={TextButton(onClick=close){Text("取消")}})
}
@Composable fun Preferences(m:Model,p:Prefs,reset:()->Unit){
    var confirm by remember { mutableStateOf(false) }
    if(confirm) Confirm("清除历史、收藏、识别包、API 密钥和本机偏好",{confirm=false}){
        m.runJob { m.searches.set(emptyList());m.knownTags.clear();m.controls.clear();m.setMedia(emptySet());m.pages.clear();m.library.clear().join();m.profiles.clear();m.portraits.evictAll();withContext(Dispatchers.IO){m.getApplication<Application>().deleteDatabase("library.db")};m.settings.set(Prefs());reset() }
    }
    Options(m,p){confirm=true}
}
@Composable fun Load(m:Model,id:String,back:()->Unit,body:@Composable (Detail,()->Unit)->Unit){
    var d by remember(id) { mutableStateOf<Detail?>(null) }
    var error by remember { mutableStateOf("") }
    var seq by remember { mutableIntStateOf(0) }
    val refresh:()->Unit={m.reconnect();d=null;error="";seq++}
    LaunchedEffect(id,seq){
        try{d=m.source.detail(id).also(m::indexLinks)}catch(e:CancellationException){throw e}catch(e:Exception){error="详情请求 · "+reason(e)}
    }
    val value=remember(d,m.grants){d?.authorize(m.grants)}
    if(value!=null) body(value,refresh)
    else Column(Modifier.safeDrawingPadding().screenScroll().padding(24.dp)){
        TextButton(onClick=back){Text("返回")}
        if(error.isBlank()) LinearProgressIndicator() else Problem(error,refresh)
    }
}
val speeds=listOf("0.5","0.75","1.25","1.5","1.75","2.0")















@Composable fun Portrait(m:Model,url:String,fallback:String=""){
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()){
        val r=size.minDimension
        drawCircle(blue,r*.16f,androidx.compose.ui.geometry.Offset(r*.5f,r*.35f))
        drawOval(blue,androidx.compose.ui.geometry.Offset(r*.21f,r*.56f),androidx.compose.ui.geometry.Size(r*.58f,r*.44f))
    }
    var failed by remember(url,fallback){mutableStateOf(false)}
    val src=if(failed || url.isBlank())fallback else url
    if(src.isNotBlank())AsyncImage(model=src,contentDescription=null,imageLoader=m.images,modifier=Modifier.fillMaxSize(),contentScale=ContentScale.Crop,onError={if(src!=fallback)failed=true})
}

@Composable fun ActorPage(m:Model,key:String,initialName:String,open:(Film)->Unit,back:()->Unit){
    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()){

        val compactHeader=maxWidth<480.dp || androidx.compose.ui.platform.LocalDensity.current.fontScale>1.35f
        val info=m.profiles[key]
        val name=info?.label.orEmpty().ifBlank{initialName}
        val original=m.portraits.get(key).orEmpty()
        val image=info?.avatar.orEmpty().ifBlank{original}
        LaunchedEffect(key,info){if(info!=null)m.library.refreshActor(info)}
        val portrait:@Composable ()->Unit={
            Box(Modifier.size(if(phonePortrait())34.dp else 44.dp).clip(RoundedCornerShape(50)).background(border),
                contentAlignment=Alignment.Center){
                Portrait(m,image,original)
            }
        }
        val profile:@Composable ()->Unit={
            Surface(shape=RoundedCornerShape(24.dp),color=panel,border=BorderStroke(1.dp,border)){
                if(phonePortrait() && androidx.compose.ui.platform.LocalDensity.current.fontScale<=1.3f)Row(Modifier.fillMaxWidth().padding(4.dp),verticalAlignment=Alignment.CenterVertically){
                    TextButton(onClick=back,contentPadding=PaddingValues(4.dp)){Text("‹ 返回",fontSize=14.sp)}
                    portrait()
                    Text(name,Modifier.weight(1f).padding(horizontal=5.dp),fontWeight=FontWeight.Bold,fontSize=14.sp,lineHeight=18.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
                    Favorite(m,Film(key,name,image),Shelf.ACTOR)
                }else if(compactHeader)Column(Modifier.fillMaxWidth().padding(8.dp)){
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
                        TextButton(onClick=back){Text("‹ 返回")}
                        Favorite(m,Film(key,name,image),Shelf.ACTOR)
                    }
                    Row(verticalAlignment=Alignment.CenterVertically){
                        portrait()
                        Text(name,Modifier.weight(1f).padding(start=8.dp),fontWeight=FontWeight.Bold,maxLines=2,overflow=TextOverflow.Ellipsis)
                    }
                }else Row(Modifier.fillMaxWidth().padding(8.dp),verticalAlignment=Alignment.CenterVertically,
                    horizontalArrangement=Arrangement.spacedBy(12.dp)){
                    TextButton(onClick=back){Text("‹ 返回")}
                    portrait()
                    Text(name,Modifier.weight(1f),fontWeight=FontWeight.Bold,maxLines=2,overflow=TextOverflow.Ellipsis,fontSize=18.sp)
                    Favorite(m,Film(key,name,image),Shelf.ACTOR)
                }
            }
        }
        Column(Modifier.fillMaxSize().padding(horizontal=16.dp)){
                profile()
                Spacer(Modifier.height(6.dp))
                Catalog(m,7,Filter("models",tag=key),open)
            }
        }
    }












