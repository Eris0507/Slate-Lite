@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
package dev.slate

import android.view.TextureView
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.*
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.*
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import kotlinx.coroutines.delay

@Composable internal fun Preview(d:Detail,target:Long,available:Boolean){
    val context=androidx.compose.ui.platform.LocalContext.current
    val manager=remember(context){context.getSystemService(android.app.ActivityManager::class.java)}
    if(!available || manager.isLowRamDevice)return
    var stable by remember(d){mutableLongStateOf(-1)}
    LaunchedEffect(d,target){stable=-1;delay(320);stable=target}
    if(stable!=target)return
    key(d,target){
        var frame by remember{mutableStateOf<android.graphics.Bitmap?>(null)}
        var finished by remember{mutableStateOf(false)}
        LaunchedEffect(Unit){delay(3000);finished=true}
        if(!finished || frame!=null)Box(Modifier.size(112.dp,63.dp)){
        if(!finished)AndroidView(factory={TextureView(it).apply{alpha=0.01f}},modifier=Modifier.matchParentSize(),
            onReset=null,onRelease={view->(view.tag as? ExoPlayer)?.run{clearVideoTextureView(view);release()};view.tag=null},
            update={view->
                if(view.tag==null)runCatching{
                    val factory=OkHttpDataSource.Factory(playbackClient(d)).setDefaultRequestProperties(d.headers)
                    val player=ExoPlayer.Builder(context)
                        .setLoadControl(DefaultLoadControl.Builder().setBufferDurationsMs(500,1500,150,300).setTargetBufferBytes(2097152).build())
                        .setMediaSourceFactory(DefaultMediaSourceFactory(factory)).build()
                    view.tag=player
                    player.volume=0f
                    player.trackSelectionParameters=player.trackSelectionParameters.buildUpon()
                        .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO,true).setTrackTypeDisabled(C.TRACK_TYPE_TEXT,true)
                        .setForceLowestBitrate(true).setMaxVideoSize(640,360).build()
                    player.setVideoTextureView(view)
                    player.addListener(object:Player.Listener{
                        override fun onPlayerError(error:PlaybackException){finished=true}
                        override fun onRenderedFirstFrame(){
                            view.postOnAnimationDelayed({
                                if(view.tag===player && !finished){
                                    frame=runCatching{view.getBitmap(192,108)}.getOrNull()
                                    finished=true
                                }
                            },40L)
                        }
                    })
                    player.setMediaItem(MediaItem.Builder().setUri(d.stream).setMimeType(d.mime).build(),target)
                    player.prepare()
                }.onFailure{finished=true}
            })
        frame?.let{androidx.compose.foundation.Image(it.asImageBitmap(),"目标画面",Modifier.size(112.dp,63.dp))}
        }
    }
}
