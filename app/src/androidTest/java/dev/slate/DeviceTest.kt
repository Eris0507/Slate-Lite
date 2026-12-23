package dev.slate

import androidx.activity.ComponentActivity
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.*

import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.*
import org.junit.Assert.*

class DeviceTest {
    @Test fun favoriteSurvivesFullScreenExit(){
        val m=Model(rule.activity.application)
        val id="layout-"+java.util.UUID.randomUUID()
        val d=Detail(Film(id,"layout"),emptyList(),"local",null,emptyMap())
        var full by mutableStateOf(false)
        var mounts=0
        try{
            rule.setContent {
                FilmLayout(m,d,full,{},{},{},{}){
                    DisposableEffect(Unit){mounts++;onDispose{}}
                }
            }
            rule.waitUntil(5000){m.library.records.value!=null}
            rule.onNodeWithText("☆ 收藏").performClick()
            rule.waitUntil(5000){m.library.records.value.orEmpty().any{it.film.id==id}}
            rule.onNodeWithText("★ 已收藏").assertIsDisplayed()
            rule.runOnIdle{full=true}
            rule.onNodeWithText("影片详情").assertDoesNotExist()
            rule.onNodeWithText("★ 已收藏").assertDoesNotExist()
            rule.runOnIdle{full=false}
            rule.onNodeWithText("影片详情").assertIsDisplayed()
            rule.onNodeWithText("★ 已收藏").assertIsDisplayed().performClick()
            rule.waitUntil(5000){m.library.records.value.orEmpty().none{it.film.id==id}}
            rule.onNodeWithText("☆ 收藏").assertIsDisplayed()
            rule.runOnIdle{assertEquals(1,mounts)}
        }finally{runBlocking{m.library.remove(Shelf.VIDEO,id).join()}}
    }
    @Test fun localShelvesAreIndependent(){
        val library=Library.get(rule.activity)
        val id="test-"+java.util.UUID.randomUUID()
        val film=Film(id,"test",duration=90000)
        runBlocking {
            try {
                Shelf.entries.forEach {library.store(it,film,17000).join()}
                library.refresh().join()
                val rows=library.records.value.orEmpty().filter{it.film.id==id}
                assertEquals(3,rows.size)
                assertEquals(17000L,rows.single{it.shelf==Shelf.HISTORY}.resume(System.currentTimeMillis()))
                library.remove(Shelf.HISTORY,id).join()
                assertEquals(2,library.records.value.orEmpty().count{it.film.id==id})
            } finally {
                Shelf.entries.forEach {library.remove(it,id).join()}
            }
        }
    }
    @get:Rule val rule=createAndroidComposeRule<ComponentActivity>()
    
    @Test fun gestures(){
        var position=10000L
        var speed=1.5f
        var boosted=false
        var taps=0
        rule.setContent { GesturePad({taps++},{position=jump(position,it,30000)},{speed=gestureSpeed(it);if(it==2f)boosted=true}) }
        val pad=rule.onNodeWithTag("pad")
        pad.performTouchInput { doubleClick(Offset(width*.25f,height*.5f)) }
        rule.runOnIdle {assertEquals(5000L,position)}
        pad.performTouchInput { advanceEventTime(500);doubleClick(Offset(width*.75f,height*.5f)) }
        rule.runOnIdle {assertEquals(10000L,position)}
        pad.performTouchInput { advanceEventTime(500);longClick(durationMillis=900) }
        rule.runOnIdle {assertTrue(boosted);assertEquals(1f,speed);assertEquals(0,taps);assertEquals(10000L,position)}
    }
    @Test fun verticalHoldDoesNotSeek(){
        val rates=mutableListOf<Float>()
        var other=0
        rule.setContent { GesturePad({other++},{other++},{rates.add(gestureSpeed(it))}){_,_,_->other++} }
        rule.onNodeWithTag("pad").performTouchInput {
            down(center)
            moveTo(center,delayMillis=900)
            moveTo(Offset(center.x,height*.1f))
            moveTo(Offset(center.x,height*.9f))
            up()
        }
        rule.runOnIdle {
            assertTrue(rates.any{it>2f} && rates.any{it<1f})
            assertEquals(1f,rates.last())
            assertEquals(0,other)
        }
    }
    @Test fun swipeCommitsOnce(){
        var commits=0
        var other=0
        var fraction=0f
        rule.setContent { GesturePad({other++},{other++},{other++}){kind,value,end->
            if(end==true && kind==Motion.SEEK){commits++;fraction=value}
        }}
        val pad=rule.onNodeWithTag("pad")
        pad.performTouchInput {swipeRight()}
        rule.runOnIdle {assertEquals(1,commits);assertTrue(fraction>0)}
        pad.performTouchInput {swipeLeft()}
        rule.runOnIdle {assertEquals(2,commits);assertTrue(fraction<0);assertEquals(0,other)}
    }
    @Test fun hotPills(){
        rule.setContent{
            var current by rememberSaveable {mutableStateOf("week")}
            HotHeader(current){current=it}
        }
        rule.onNodeWithText("热门影片").assertDoesNotExist()
        rule.onNodeWithText("本周热门").assertIsSelected()
        rule.onNodeWithText("今日热门").performClick().assertIsSelected()
    }
    @Test fun tagMenu(){
        val tester=androidx.compose.ui.test.junit4.StateRestorationTester(rule)
        tester.setContent {
            var id by rememberSaveable {mutableStateOf(initialTag)}
            TagBar(id,{id=it},"",emptyList()){}
        }
        rule.onNodeWithText("标签选片").assertDoesNotExist()
        rule.onNodeWithTag("tagChips").performScrollToNode(hasText("运动装"))
        rule.onNodeWithText("运动装").performClick()
        rule.onNodeWithText("✓ 运动装").assertIsSelected()
        tester.emulateSavedInstanceStateRestore()
        rule.onNodeWithText("✓ 运动装").assertIsSelected()
        rule.onNodeWithTag("tagGroups").performScrollToNode(hasText("身材"))
        rule.onNodeWithText("身材").performClick()
        rule.onNodeWithTag("tagChips").performScrollToNode(hasText("短发"))
        rule.onNodeWithText("短发").performClick()
        rule.onNodeWithText("✓ 短发").assertIsSelected()
    }
    @Test fun restoresSearch(){
        val tester=androidx.compose.ui.test.junit4.StateRestorationTester(rule)
        val m=Model(rule.activity.application)
        tester.setContent { Catalog(m,4){} }
        rule.onNode(hasSetTextAction()).performTextInput("sample")
        tester.emulateSavedInstanceStateRestore()
        rule.onNode(hasSetTextAction()).assertTextContains("sample")
        rule.onNodeWithText("清除").performClick()
        rule.onNode(hasSetTextAction()).assertTextEquals("搜索影片","")
    }
}













