package dev.slate

import android.content.Context
import androidx.compose.runtime.*

internal fun validAddress(input:String)=input=="https://jable.tv/"

class ControlPrefs(private val app:Context){
    private val prefs=app.getSharedPreferences("controls",0)
    val unlocked get()=prefs.getBoolean("entered",false)
    fun unlock(){prefs.edit().putBoolean("entered",true).apply()}
    var gestures by mutableStateOf(Gestures.load(app));private set
    fun saveGestures(value:Gestures){gestures=value;value.save(app)}
    private var seconds by mutableIntStateOf(prefs.getInt("timeout",4))
    var timeout:Int
        get()=seconds
        set(value){seconds=value;prefs.edit().putInt("timeout",value).apply()}
    fun clear(){saveGestures(Gestures());seconds=4;prefs.edit().clear().apply()}
}
