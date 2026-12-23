package dev.slate

import android.content.Context
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.json.JSONArray

internal class Searches(context:Context){
    private val prefs=context.getSharedPreferences("searches",0)
    var words by mutableStateOf(runCatching{
        val a=JSONArray(prefs.getString("words","[]"))
        List(a.length()){a.getString(it)}
    }.getOrDefault(emptyList()));private set
    fun set(next:List<String>){
        words=next.distinct().take(20)
        prefs.edit().putString("words",JSONArray(words).toString()).apply()
    }
    fun add(q:String){if(q.isNotBlank())set(listOf(q.trim().take(120))+words)}
}

internal fun refine(items:List<Film>,order:String,length:String,tags:List<String>,known:Map<String,Set<String>>):List<Film>{
    val matches=items.filter{f->
        tags.all{it in f.tags || known[f.id]?.contains(it)==true} && when(length){
            "30 分钟内"->f.duration in 1..1800000L
            "30–60 分钟"->f.duration in 1800001..3600000L
            "超 60 分钟"->f.duration>3600000
            else->true
        }
    }
    return when(order){
        "最多观看"->matches.sortedByDescending{it.views}
        "最多收藏"->matches.sortedByDescending{it.hearts}
        else->matches
    }
}

@Composable internal fun SearchTools(m:Model,films:List<Film>,q:String,change:(String)->Unit,order:String,length:String,tags:List<String>,
    update:(String,String,List<String>)->Unit){
    var pending by remember(q){mutableStateOf<List<String>>(emptyList())}
    var problem by remember(q){mutableStateOf("")}
    LaunchedEffect(pending,q){
        if(pending.isNotEmpty()){
            try{
                for(id in pending){
                    kotlinx.coroutines.delay(450)
                    m.indexLinks(m.source.detail(id))
                }
            }catch(e:kotlinx.coroutines.CancellationException){throw e}
            catch(e:Exception){problem=reason(e)}
            pending=emptyList()
        }
    }
    var dialog by rememberSaveable{mutableStateOf(false)}
    val saved by m.library.records.collectAsState()
    val actors=(m.profiles.values.map{it.label}+saved.orEmpty().filter{it.shelf==Shelf.ACTOR}.map{it.film.title})
    val history=m.searches
    Strip{
        TextButton(onClick={dialog=true}){Text("筛选已加载 · ${tags.size} 标签")}
        if(order.isNotEmpty() || length.isNotEmpty() || tags.isNotEmpty()){
            TextButton(onClick={pending=emptyList();update("","",emptyList())}){Text("重置")}
            if(tags.isNotEmpty()){
                val missing=films.filter{it.id !in m.knownTags}
                if(pending.isNotEmpty())TextButton(onClick={pending=emptyList()}){Text("停止补全")}
                else if(missing.isNotEmpty())TextButton(onClick={
                    problem=""
                    pending=missing.take(6).map{it.id}
                }){Text("联网补全标签 · ${minOf(6,missing.size)} 部")}
                if(problem.isNotBlank())Text(problem,color=muted)
            }
            Text(listOf(order,length).plus(tags.map{tagNames[it]?:it}).filter{it.isNotBlank()}.joinToString(" · "),color=blue)
        }
        if(q.isNotBlank()){
            actors.distinct().filter{it.contains(q.trim(),true)}.take(6).forEach{name->
                TextButton(onClick={change(name)}){Text("演员 · $name")}
            }
            matchingTags(q).values.flatMap{it.values}.take(8).forEach{name->
                TextButton(onClick={change(name)}){Text("标签 · $name")}
            }
        }
        if(history.words.isNotEmpty()){
            TextButton(onClick={history.set(emptyList())}){Text("清空搜索历史")}
            history.words.forEach{word->
                TextButton(onClick={change(word)}){Text(word)}
                TextButton(onClick={history.set(history.words-word)}){Text("删除")}
            }
        }
    }
    LaunchedEffect(tags.isEmpty()){if(tags.isEmpty())pending=emptyList()}
    if(dialog)AlertDialog(onDismissRequest={dialog=false},containerColor=panel,title={Text("筛选已加载结果")},
        text={Column(Modifier.verticalScroll(rememberScrollState())){
            Choose("站点顺序",order,listOf("最多观看","最多收藏")){update(it,length,tags)}
            Choose("全部时长",length,listOf("30 分钟内","30–60 分钟","超 60 分钟")){update(order,it,tags)}
            Text("需同时符合所选标签。只按卡片和详情标签匹配。完成后可点「联网补全标签」，每次查询至多 6 部详情，资料不全可能漏项。",color=muted)
            var term by rememberSaveable{mutableStateOf("")}
            OutlinedTextField(term,{term=it},label={Text("查找标签")},singleLine=true)
            val choices=matchingTags(term).values.flatMap{it.toList()}
            androidx.compose.foundation.lazy.LazyColumn(Modifier.height(200.dp)){
                items(choices.size){i->
                    val (id,name)=choices[i]
                    FilterChip(id in tags,{update(order,length,if(id in tags)tags-id else tags+id)},label={Text(name)},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp))
                }
            }
        }},
        confirmButton={TextButton(onClick={dialog=false}){Text("完成")}},
        dismissButton={TextButton(onClick={update("","",emptyList())}){Text("重置")}})
}
