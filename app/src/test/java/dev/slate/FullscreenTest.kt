package dev.slate

import android.content.pm.ActivityInfo
import org.junit.Assert.*
import org.junit.Test

class FullscreenTest {
    @Test fun explicitExpandSurvivesRotation(){
        assertTrue(showFullscreen(true,false,false))
        assertTrue(showFullscreen(true,true,false))
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,playbackOrientation(false,true,-1))
    }
    @Test fun collapseWhileStillLandscape(){
        assertTrue(showFullscreen(false,true,false))
        assertFalse(showFullscreen(false,true,true))
        assertFalse(showFullscreen(false,false,false))
    }
    @Test fun lockUnlockAndRestore(){
        val original=ActivityInfo.SCREEN_ORIENTATION_USER
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_LOCKED,playbackOrientation(true,true,original))
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,playbackOrientation(false,true,original))
        assertEquals(original,playbackOrientation(false,false,original))
    }
}
