package dev.slate

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.test.core.app.ActivityScenario
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.atomic.AtomicBoolean

class RotationTest {
    @Test fun keepsActivityOnOrientationChange(){
        ActivityScenario.launch(MainActivity::class.java).use { scenario->
            lateinit var initial:MainActivity
            var wanted=Configuration.ORIENTATION_UNDEFINED
            scenario.onActivity { a->
                initial=a
                val landscape=a.resources.configuration.orientation==Configuration.ORIENTATION_LANDSCAPE
                wanted=if(landscape)Configuration.ORIENTATION_PORTRAIT else Configuration.ORIENTATION_LANDSCAPE
                a.requestedOrientation=if(landscape)ActivityInfo.SCREEN_ORIENTATION_PORTRAIT else ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            }
            val rotated=AtomicBoolean()
            try{
                for(i in 0 until 50){
                    Thread.sleep(100)
                    scenario.onActivity{a->
                        assertSame(initial,a)
                        rotated.set(a.resources.configuration.orientation==wanted)
                    }
                    if(rotated.get())break
                }
                assertTrue("Orientation request must take effect on this test display",rotated.get())
            }finally{scenario.onActivity{it.requestedOrientation=ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED}}
        }
    }
}
