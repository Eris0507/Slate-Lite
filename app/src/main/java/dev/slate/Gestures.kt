package dev.slate

import android.content.Context

data class Gestures(val seconds:Int=5,val rate:Int=20,val light:Boolean=true,val sound:Boolean=true,
                    val pause:Boolean=false,val zoom:Boolean=false,val exit:Boolean=false){
    companion object{
        fun load(c:Context)=with(c.getSharedPreferences("gestures",0)){
            Gestures(getInt("seconds",5),getInt("rate",20),getBoolean("light",true),getBoolean("sound",true),
                getBoolean("pause",false),getBoolean("zoom",false),getBoolean("exit",false))
        }
    }
    fun save(c:Context)=c.getSharedPreferences("gestures",0).edit()
        .putInt("seconds",seconds).putInt("rate",rate).putBoolean("light",light).putBoolean("sound",sound)
        .putBoolean("pause",pause).putBoolean("zoom",zoom).putBoolean("exit",exit).apply()
}
