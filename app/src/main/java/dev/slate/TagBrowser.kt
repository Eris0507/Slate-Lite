package dev.slate

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable private fun TagButton(name:String,active:Boolean,group:Boolean=false,click:()->Unit){
    val shape=RoundedCornerShape(if(group)14.dp else 24.dp)
    Box(Modifier.then(if(phonePortrait())Modifier.widthIn(max=180.dp) else Modifier).heightIn(min=48.dp).clip(shape)
        .background(when{active && group->Color(0xff293e60);active->Color(0xff1e40af);group->Color.Transparent;else->ink})
        .then(if(group && active) Modifier.border(1.dp,focusBlue,shape) else Modifier)
        .selectable(active,role=if(group)Role.Tab else Role.RadioButton,onClick=click)
        .padding(horizontal=if(group)12.dp else 16.dp),contentAlignment=Alignment.Center){
        Text(if(active && !group)"✓ $name" else name,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis,maxLines=1,
            fontWeight=if(active)FontWeight.Bold else FontWeight.Medium,
            color=if(active)Color.White else Color(0xffc4d1e5))
    }
}

@Composable fun TagBar(current:String,select:(String)->Unit,sort:String,sorts:List<String>,sortBy:(String)->Unit){
    var group by rememberSaveable {mutableStateOf(groupForTag(current))}
    var query by rememberSaveable {mutableStateOf("")}
    val focus=LocalFocusManager.current
    val groups=rememberLazyListState()
    val chips=rememberLazyListState()
    val labels=remember(group,query){visibleTags(group,query)}
    val names=remember{tagGroups.keys.toList()}
    LaunchedEffect(group,query,current){
        val i=labels.indexOfFirst{it.first==current}
        if(labels.isNotEmpty())chips.scrollToItem((i-1).coerceAtLeast(0))
        val g=names.indexOf(group)
        if(groups.layoutInfo.visibleItemsInfo.none{it.index==g})groups.scrollToItem(g.coerceAtLeast(0))
    }
    Surface(Modifier.fillMaxWidth().padding(top=6.dp),shape=RoundedCornerShape(20.dp),
        color=panel,border=BorderStroke(1.dp,border)){
        Column(Modifier.padding(if(phonePortrait())5.dp else 8.dp),verticalArrangement=Arrangement.spacedBy(if(phonePortrait())2.dp else 6.dp)){
            BoxWithConstraints(Modifier.fillMaxWidth()){
                val searchWidth=if(phonePortrait())(maxWidth*.49f).coerceAtLeast(132.dp) else (maxWidth*.23f).coerceIn(136.dp,192.dp)
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,
                    horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    OutlinedTextField(query,{query=it},Modifier.width(searchWidth),singleLine=true,
                        placeholder={Text("查找标签",maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)},shape=RoundedCornerShape(16.dp),
                        trailingIcon=if(query.isBlank())null else {{IconButton(onClick={query="";focus.clearFocus()},modifier=Modifier.semantics{contentDescription="清除标签搜索"}){Text("×")}}})
                    LazyRow(Modifier.weight(1f).selectableGroup().testTag("tagGroups"),state=groups,
                        horizontalArrangement=Arrangement.spacedBy(4.dp)){
                        items(names,key={it}){name->
                            TagButton(name,group==name && query.isBlank(),true){
                                focus.clearFocus()
                                query=""
                                group=name
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color=border)
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                if(labels.isEmpty())Text("没有匹配的标签",Modifier.weight(1f).padding(start=12.dp),color=muted)
                else LazyRow(Modifier.weight(1f).selectableGroup().testTag("tagChips"),state=chips,
                    horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    items(labels,key={it.first}){(id,name)->
                        TagButton(name,id==current){
                            focus.clearFocus()
                            group=groupForTag(id)
                            query=""
                            select(id)
                        }
                    }
                }
                if(sorts.isNotEmpty())Box(if(phonePortrait())Modifier.widthIn(max=138.dp) else Modifier){Choose("默认排序",sort,sorts,select=sortBy)}
            }
        }
    }
}

