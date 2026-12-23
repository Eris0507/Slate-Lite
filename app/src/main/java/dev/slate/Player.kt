@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
package dev.slate

import android.content.pm.ActivityInfo
import android.view.SurfaceView
import androidx.compose.ui.graphics.graphicsLayer
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.*
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.*
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import kotlinx.coroutines.delay
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.io.IOException

import androidx.compose.foundation.shape.RoundedCornerShape
import android.media.AudioManager
import android.provider.Settings
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

fun playbackError(e:PlaybackException):String {
    val status=generateSequence<Throwable>(e){it.cause}.filterIsInstance<HttpDataSource.InvalidResponseCodeException>().firstOrNull()
    if(status!=null) return reason(Status(status.responseCode))+"，可重新获取播放地址"
    return when(e.errorCode){
        2001,2002->"网络中断或超时"
        in 3000..3999,4004,4005->"不支持该媒体格式或清单无效"
        in 4000..4999->"设备解码失败"
        in 6000..6999->"受保护的媒体无法播放"
        else->"无法播放（${e.errorCode}）"
    }
}
fun createPlayer(a:MainActivity,d:Detail,meter:MediaRate):ExoPlayer {
    val client=playbackClient(d).newBuilder().addNetworkInterceptor(meter).build()
    val factory=OkHttpDataSource.Factory(client).setDefaultRequestProperties(d.headers)
    return ExoPlayer.Builder(a).setMediaSourceFactory(DefaultMediaSourceFactory(factory))
        .setLoadControl(androidx.media3.exoplayer.DefaultLoadControl.Builder()
            .setBufferDurationsMs(15000,45000,1500,3000).build())
        .setAudioAttributes(AudioAttributes.DEFAULT,true).setHandleAudioBecomingNoisy(true).build()
}
fun ExoPlayer.heightLimit(height:Int){
    val b=trackSelectionParameters.buildUpon().clearOverridesOfType(C.TRACK_TYPE_VIDEO)
    if(height>0){
        val group=currentTracks.groups.firstOrNull { g-> g.type==C.TRACK_TYPE_VIDEO &&
            (0 until g.length).any{g.isTrackSupported(it)&&g.getTrackFormat(it).height==height} } ?: return
        val track=(0 until group.length).first{group.isTrackSupported(it)&&group.getTrackFormat(it).height==height}
        b.setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup,track))
    }
    trackSelectionParameters=b.build()
}
@Composable fun PlayerScreen(m:Model,id:String,start:Long,p:Prefs,back:()->Unit,open:(Film)->Unit,follow:(FilmLink)->Unit){
    val landscape=!portraitWindow()
    var manual by rememberSaveable(id){mutableStateOf(false)}
    var dismissed by rememberSaveable(id,landscape){mutableStateOf(false)}
    val full=showFullscreen(manual,landscape,dismissed)
    Load(m,id,back){d,refresh->
        FilmLayout(m,d,full && d.stream.isNotBlank(),open,back,follow,refresh){
            if(d.stream.isNotBlank()) VideoContent(m,id,start,p,back,d,refresh,full,manual){ expand ->
                    manual=expand
                    dismissed=!expand
                }
            else Cover(m,d.film,fill=true)
        }
    }
}

@Composable fun VideoContent(m:Model,id:String,start:Long,p:Prefs,back:()->Unit,d:Detail,refresh:()->Unit,full:Boolean,manual:Boolean,setFull:(Boolean)->Unit){
    var pos by rememberSaveable(id){mutableLongStateOf(start)}
    var play by rememberSaveable(id){mutableStateOf(true)}
    var locked by rememberSaveable {mutableStateOf(false)}
    val a=androidx.activity.compose.LocalActivity.current as MainActivity
    val owner=LocalLifecycleOwner.current
    val view=LocalView.current
    val audio=remember(a){a.getSystemService(AudioManager::class.java)}
    DisposableEffect(a){
        val original=a.window.attributes.screenBrightness
        onDispose {a.window.attributes=a.window.attributes.apply{screenBrightness=original}}
    }
    BackHandler(full || locked){if(locked) locked=false else setFull(false)}
    DisposableEffect(view){
        val ctrl=WindowCompat.getInsetsController(a.window,view)
        ctrl.systemBarsBehavior=WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE

        onDispose{ctrl.show(WindowInsetsCompat.Type.systemBars())}
    }
    LaunchedEffect(view,full){
        val ctrl=WindowCompat.getInsetsController(a.window,view)
        if(full)ctrl.hide(WindowInsetsCompat.Type.systemBars()) else ctrl.show(WindowInsetsCompat.Type.systemBars())
    }
    val originalOrientation=remember(a){a.requestedOrientation}
    DisposableEffect(a){
        onDispose { if(a.requestedOrientation!=originalOrientation) a.requestedOrientation=originalOrientation }
    }
    LaunchedEffect(a,locked,manual){
        val target=playbackOrientation(locked,manual,originalOrientation)
        if(a.requestedOrientation!=target) a.requestedOrientation=target
    }
        key(d){
        val meter=remember { MediaRate() }
        val player=remember { createPlayer(a,d,meter) }
        val g=m.controls.gestures
        var zoom by rememberSaveable{mutableFloatStateOf(1f)}
        var tools by rememberSaveable{mutableStateOf(false)}
        val metrics=remember(player){PlaybackMetrics()}
        fun seek(target:Long){metrics.seek();player.seekTo(target)}
        var total by remember { mutableLongStateOf(d.film.duration) }
        var controls by remember { mutableStateOf(true) }
        var holdSpeed by remember { mutableStateOf<Float?>(null) }
        var sessionSpeed by rememberSaveable(p.speed){mutableStateOf(p.speed)}
        val held=holdSpeed!=null
        fun adjustHold(speed:Float?){
            holdSpeed=speed
            
        }
        var notice by remember { mutableStateOf("") }
        var tick by remember { mutableIntStateOf(0) }
        var error by remember { mutableStateOf("") }
        var heights by remember { mutableStateOf(listOf<Int>()) }
        var current by remember { mutableIntStateOf(0) }
        var previous by remember { mutableIntStateOf(-1) }
        var initialized by remember { mutableStateOf(false) }
        var ready by remember { mutableStateOf(false) }
        var buffering by remember {mutableStateOf(true)}
        var ratio by remember { mutableFloatStateOf(16/9f) }
        var drag by remember { mutableStateOf<Float?>(null) }
        var slide by remember {mutableStateOf<Motion?>(null)}
        var origin by remember {mutableLongStateOf(0)}
        var level by remember {mutableFloatStateOf(0f)}
        var levelText by remember {mutableStateOf("")}
        var menu by remember {mutableStateOf(false)}
        var speedsOpen by remember {mutableStateOf(false)}
        var qualityMenu by remember {mutableStateOf(false)}
        var crop by rememberSaveable {mutableStateOf(false)}
        var interaction by remember {mutableIntStateOf(0)}
        val latest by rememberUpdatedState(p)
        fun say(s:String){notice=s;tick++}
        var watched by remember(player){mutableStateOf(false)}
        var ended by remember(player){mutableStateOf(false)}
        fun persist(){
            if(!watched)return
            val length=total.coerceAtLeast(0)
            m.library.store(Shelf.HISTORY,d.film.copy(duration=length),if(ended && length>0)length else pos.coerceAtLeast(0))
        }
        fun save(){
            if(!ready)return
            val at=player.currentPosition.coerceAtLeast(0)
            if(at>0 || error.isEmpty())pos=at
            persist()
        }
        fun skip(right:Boolean){
            pos=(player.currentPosition+g.seconds*(if(right)1000L else -1000L)).coerceIn(0,if(total>0)total else Long.MAX_VALUE)
            seek(pos)
            say((if(right)"+" else "−")+g.seconds+" 秒")
        }
        fun swipe(kind:Motion,delta:Float,end:Boolean?){
            val stream=AudioManager.STREAM_MUSIC
            if(slide==null){
                slide=kind
                origin=player.currentPosition.coerceAtLeast(0)
                level=when(kind){
                    Motion.LIGHT->a.window.attributes.screenBrightness.takeIf{it>=0}
                        ?: (Settings.System.getInt(a.contentResolver,Settings.System.SCREEN_BRIGHTNESS,128)/255f)
                    Motion.SOUND->audio.getStreamVolume(stream).toFloat()/audio.getStreamMaxVolume(stream).coerceAtLeast(1)
                    else->0f
                }
            }
            when(kind){
                Motion.SEEK->{
                    if(total>0 && ready){
                        val target=swipeTime(origin,total,delta)
                        drag=target.toFloat()
                        if(end==true){pos=target;seek(target)}
                    }else levelText="暂时无法定位"
                }
                Motion.LIGHT->{
                    val v=(level+if(end==false)0f else delta).coerceIn(.02f,1f)
                    a.window.attributes=a.window.attributes.apply {screenBrightness=v}
                    levelText="亮度  "+(v*100).roundToInt()+"%"
                }
                Motion.SOUND->{
                    val max=audio.getStreamMaxVolume(stream).coerceAtLeast(1)
                    val v=((level+if(end==false)0f else delta).coerceIn(0f,1f)*max).roundToInt()
                    levelText=try{
                        if(audio.getStreamVolume(stream)!=v)audio.setStreamVolume(stream,v,0)
                        "媒体音量  "+(audio.getStreamVolume(stream)*100f/max).roundToInt()+"%"
                    }catch(e:SecurityException){"音量由系统控制"}
                }
                else->Unit
            }
            if(end!=null){
                slide=null;drag=null;interaction++
                if(end==true && kind!=Motion.SEEK)say(levelText)
            }
        }
        LaunchedEffect(full){tools=false}
        LaunchedEffect(controls,play,ready,buffering,slide,menu,speedsOpen,qualityMenu,interaction,held,drag!=null,error){
            if(controls && play && ready && !buffering && slide==null && !menu && !speedsOpen && !qualityMenu && !held && drag==null && error.isEmpty()){
                delay(m.controls.timeout*1000L)
                controls=false
            }
        }
        DisposableEffect(player,owner){
            val listener=object:Player.Listener {
                override fun onRenderedFirstFrame(){metrics.rendered()}
                override fun onVideoSizeChanged(size:VideoSize){
                    if(size.height>0 && size.width>0) ratio=size.width*size.pixelWidthHeightRatio/size.height
                }
                override fun onTracksChanged(tracks:Tracks){
                    heights=tracks.groups.filter{it.type==C.TRACK_TYPE_VIDEO}.flatMap{ g->
                        (0 until g.length).filter{g.isTrackSupported(it)}.map{g.getTrackFormat(it).height}
                    }.filter{it>0}.distinct().sortedDescending()
                    if(!initialized && heights.isNotEmpty()){
                        initialized=true
                        current=quality(latest.quality,heights)
                        if(current>0)player.heightLimit(current)
                    }
                }
                override fun onPlaybackStateChanged(state:Int){
                    buffering=state==Player.STATE_BUFFERING
                    metrics.state(state)
                    if(state==Player.STATE_READY){
                        ready=true
                        if(player.duration>0)total=player.duration
                    }
                    if(state==Player.STATE_ENDED){ended=true;play=false;save()}
                }
                override fun onPlayerError(e:PlaybackException){
                    if(previous>=0 && !playbackError(e).contains("HTTP 403") && !playbackError(e).contains("HTTP 401")){
                        current=previous;previous=-1
                        player.heightLimit(current)
                        m.pref(latest.copy(quality=current))
                        say("切换失败，恢复原档位 · "+playbackError(e))
                        player.prepare()
                    }else {buffering=false;error="媒体请求 · "+playbackError(e);save();player.pause()}
                }
            }
            player.addListener(listener)
            player.setMediaItem(MediaItem.Builder().setMediaId(id).setUri(d.stream).setMimeType(d.mime).build(),pos)
            player.prepare()
            val lifecycle=LifecycleEventObserver { _,event->
                when(event){
                    Lifecycle.Event.ON_RESUME->player.playWhenReady=play
                    Lifecycle.Event.ON_PAUSE->{if(holdSpeed!=null)adjustHold(null);player.pause();save()}
                    else->Unit
                }
            }
            owner.lifecycle.addObserver(lifecycle)
            onDispose { save();owner.lifecycle.removeObserver(lifecycle);player.removeListener(listener);player.clearVideoSurface();player.release() }
        }
        LaunchedEffect(buffering){
            if(buffering){delay(30000);if(buffering && error.isBlank()){save();error="缓冲超时，请检查网络后重试";player.stop()}}
        }
        LaunchedEffect(tick){delay(1200);notice=""}
        LaunchedEffect(previous,current){if(previous>=0){delay(5000);previous=-1}}
        LaunchedEffect(player,sessionSpeed,holdSpeed){player.setPlaybackSpeed(holdSpeed?:sessionSpeed)}
        LaunchedEffect(player){

            var samples=0
            while(true){
                delay(250)
                if(ready && player.isPlaying){
                    pos=player.currentPosition
                    if(player.duration>0)total=player.duration
                    watched=true
                    ended=false
                    if(samples++%12==0)persist()

                }
            }
        }
        var speedText by remember(player){mutableStateOf("— KB/s")}

        LaunchedEffect(player){


            while(true){
                delay(500)
                speedText=rateText(meter.sample())



            }
        }

            BoxWithConstraints(Modifier.fillMaxSize().clipToBounds().background(Color.Black),contentAlignment=Alignment.Center){
                val frame=if(crop){if(maxWidth/maxHeight>ratio)Modifier.requiredSize(maxWidth,maxWidth/ratio) else Modifier.requiredSize(maxHeight*ratio,maxHeight)}else if(maxWidth/maxHeight>ratio)Modifier.fillMaxHeight().aspectRatio(ratio,false)
                    else Modifier.fillMaxWidth().aspectRatio(ratio)
                AndroidView(factory={SurfaceView(it).also { surface->
                    if(android.os.Build.VERSION.SDK_INT>=34) surface.setSurfaceLifecycle(SurfaceView.SURFACE_LIFECYCLE_FOLLOWS_VISIBILITY)
                    player.setVideoSurfaceView(surface)
                }},
                    modifier=frame.then(if(g.zoom)Modifier.graphicsLayer(scaleX=zoom,scaleY=zoom) else Modifier),onReset=null,onRelease={it.keepScreenOn=false;it.visibility=android.view.View.INVISIBLE},update={it.keepScreenOn=play})
                val short=maxHeight<268.dp
                if(locked){
                    Box(Modifier.fillMaxSize().pointerInput(Unit){detectTapGestures{controls=!controls}})
                    if(controls)Box(Modifier.align(Alignment.CenterEnd).safeDrawingPadding()){PadButton(Glyph.UNLOCK){locked=false;interaction++}}
                }else GesturePad({controls=!controls},{skip(it)},::adjustHold,g,
                    {play=!play;player.playWhenReady=play;interaction++},{if(full)setFull(false)},
                    {if(it.isFinite())zoom=(zoom*it).coerceIn(1f,3f)},::swipe)
                val phone=phonePortrait()
                val inlineVideo=!full
                val compact=maxHeight<320.dp || maxWidth<540.dp
                if(!locked && controls && slide==null && !held && error.isBlank()){
                    Row(Modifier.align(Alignment.TopCenter).fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(.68f),Color.Transparent)))
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top+WindowInsetsSides.Horizontal))
                        .padding(horizontal=if(phone)4.dp else 8.dp).padding(bottom=if(phone)0.dp else 12.dp),verticalAlignment=Alignment.CenterVertically){
                        if(inlineVideo){
                            Spacer(Modifier.weight(1f))
                        }else{
                        PadButton(Glyph.BACK){setFull(false)}
                        Text(d.film.title,Modifier.weight(1f).padding(horizontal=8.dp),color=Color.White,maxLines=1,
                            lineHeight=if(phone)19.sp else androidx.compose.ui.unit.TextUnit.Unspecified,fontSize=if(compact)14.sp else 16.sp,overflow=TextOverflow.Ellipsis)
                        
                        }
                        if(short && !tools)TextButton(onClick={tools=true;interaction++}){Text("工具",color=Color.White)}
                        PadButton(Glyph.LOCK){locked=true;interaction++}
                        Box{
                            PadButton(Glyph.MORE){menu=true}
                            DropdownMenu(menu,{menu=false}){
                                DropdownMenuItem(text={Text(if(crop)"适应画面" else "填满画面")},onClick={crop=!crop;menu=false})
                                DropdownMenuItem(text={Text("重连并继续播放")},onClick={menu=false;save();refresh()})
                                if(compact){
                                    if(heights.isNotEmpty()) (listOf(0)+heights).forEach{h->
                                        DropdownMenuItem(text={Text("清晰度 · "+if(h==0)"自动" else "${h}p")},onClick={
                                            menu=false
                                            if(h!=current){previous=current;current=h;player.heightLimit(h);m.pref(p.copy(quality=h))}
                                        })
                                    }
                                    (speeds+"1.0").sortedBy{it.toFloat()}.forEach{v->
                                        DropdownMenuItem(text={Text("倍速 · $v×")},onClick={menu=false;sessionSpeed=v.toFloat();m.pref(p.copy(speed=v.toFloat()))})
                                    }
                                }
                                DropdownMenuItem(text={Text(metrics.report(),color=muted)},onClick={menu=false})
                                DropdownMenuItem(text={Text("查看手势")},onClick={menu=false;m.pref(p.copy(guide=true))})
                            }
                        }
                    }
                    if(!buffering && notice.isEmpty() && drag==null){
                        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(if(phone)16.dp else if(compact || inlineVideo)24.dp else 32.dp)){
                            PadButton(Glyph.REWIND,48,seconds=g.seconds){skip(false);interaction++}
                            PadButton(if(play)Glyph.PAUSE else Glyph.PLAY,if(compact || inlineVideo)52 else 58,true){
                                if(player.playbackState==Player.STATE_ENDED){seek(0)}
                                play=!play;player.playWhenReady=play;interaction++
                            }
                            PadButton(Glyph.FORWARD,48,seconds=g.seconds){skip(true);interaction++}
                        }
                    }
                    Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent,Color.Black.copy(.78f))))
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom+WindowInsetsSides.Horizontal))
                        .padding(horizontal=if(compact)6.dp else 18.dp).padding(bottom=if(phone)0.dp else 4.dp)){
                        if(!short || !tools)Row(verticalAlignment=Alignment.CenterVertically){
                            Box(Modifier.weight(1f)){
                                Timeline(drag?.toLong()?:pos,total,{if(drag==null)origin=pos;drag=it},{
                                    drag?.let{pos=it.toLong();seek(pos)};drag=null;interaction++
                                },compact)
                            }
                            if(short)PadButton(if(full)Glyph.SHRINK else Glyph.EXPAND){setFull(!full);interaction++}
                        }
                        if(!short || tools)Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                            BoxWithConstraints(Modifier.weight(1f)){
                                val available=maxWidth
                                Row(Modifier.horizontalScroll(rememberScrollState()).widthIn(min=available),
                                    horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
                                    Row(verticalAlignment=Alignment.CenterVertically){
                                        if(short)TextButton(onClick={tools=false;interaction++}){Text("进度",color=blue)}
                                        TextButton(onClick={zoom=1f;crop=!crop;interaction++}){
                                            Text(if(crop)"填满画面" else "适应画面",color=Color.White)
                                        }
                                    }
                                    Row(verticalAlignment=Alignment.CenterVertically){
                                        Box{

                                            TextButton(onClick={qualityMenu=true;menu=false;interaction++}){Text(if(current==0)"自动画质" else "${current}p",color=Color.White)}
                                            DropdownMenu(qualityMenu,{qualityMenu=false}){
                                                (listOf(0)+heights).forEach{h->
                                                    DropdownMenuItem(text={Text((if(h==current)"✓ " else "")+if(h==0)"自动" else "${h}p")},onClick={
                                                        qualityMenu=false;interaction++
                                                        if(h!=current){previous=current;current=h;player.heightLimit(h);m.pref(p.copy(quality=h))}
                                                    })
                                                }
                                            }
                                        }
                                        Box{

                                            TextButton(onClick={speedsOpen=true;interaction++}){Text("${sessionSpeed}×",color=Color.White)}
                                            DropdownMenu(speedsOpen,{speedsOpen=false}){
                                                (speeds+"1.0").sortedBy{it.toFloat()}.forEach{v->
                                                    DropdownMenuItem(text={Text((if(v.toFloat()==sessionSpeed)"✓ " else "")+v+"×")},onClick={
                                                        speedsOpen=false;interaction++;sessionSpeed=v.toFloat();m.pref(p.copy(speed=v.toFloat()))
                                                    })
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            PadButton(if(full)Glyph.SHRINK else Glyph.EXPAND){tools=false;setFull(!full);interaction++}
                        }
                    }
                }
                when{
                    error.isNotBlank()->Column(Modifier.then(if(phone && full)Modifier.safeDrawingPadding() else Modifier).background(ink,smallShape).verticalScroll(rememberScrollState()).padding(16.dp)){
                        Text(error,color=Color.White)
                        Primary("重连并从 "+clock(pos)+" 继续"){save();refresh()}
                        TextButton(onClick={if(full)setFull(false) else back()}){Text("返回")}
                    }
                    drag!=null->Row(verticalAlignment=Alignment.CenterVertically){
                        Preview(d,drag!!.toLong(),ready && !buffering && player.bufferedPosition-player.currentPosition>3000)
                        SeekBadge(origin,drag!!.toLong(),total)
                    }
                    slide!=null || held || notice.isNotEmpty()->Text(when{
                        held->"$holdSpeed×  长按调速"
                        slide!=null->levelText
                        else->notice
                    },Modifier.background(ink,smallShape).then(if(phone)Modifier.heightIn(max=76.dp).verticalScroll(rememberScrollState()).padding(6.dp) else Modifier.padding(16.dp)),color=Color.White)
                    buffering->Column(Modifier.background(Color(0xe6101726),RoundedCornerShape(16.dp)).then(if(phone)Modifier.heightIn(max=76.dp).verticalScroll(rememberScrollState()).padding(horizontal=8.dp) else Modifier.padding(horizontal=24.dp,vertical=12.dp)),horizontalAlignment=Alignment.CenterHorizontally){
                        Text(speedText,color=Color.White,style=MaterialTheme.typography.titleLarge)
                        Text(if(ready)"正在缓冲" else "正在加载",color=blue,fontSize=14.sp)
                    }
                }
            }
        }
        if(p.guide) AlertDialog(onDismissRequest={m.pref(p.copy(guide=false))},title={Text("播放手势")},
            text={Text(guideText)},confirmButton={TextButton(onClick={m.pref(p.copy(guide=false))}){Text("知道了")}})
    }






internal fun playbackOrientation(locked:Boolean,manual:Boolean,original:Int)=when {
    locked -> ActivityInfo.SCREEN_ORIENTATION_LOCKED
    manual -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    else -> original
}

internal fun showFullscreen(manual:Boolean,landscape:Boolean,dismissed:Boolean)=manual || (landscape && !dismissed)
