package dev.slate
import org.junit.Test
import org.junit.Assert.*

class MobileHomeTest {
    @Test fun phoneWidths(){
        for(w in listOf(320,360,384,412,480))
            assertTrue(compactGrid(narrowPortrait(w,true),w-24f))
    }
    @Test fun keepOtherLayouts(){
        assertFalse(compactGrid(true,250f))
        assertTrue(compactGrid(true,360f))
        assertFalse(compactGrid(narrowPortrait(800,true),768f))
        assertFalse(compactGrid(narrowPortrait(420,false),388f))
    }
    @Test fun sharedCardBoundary(){
        assertTrue(compactGrid(true,264f))
        assertFalse(compactGrid(true,263f))
        assertFalse(compactGrid(false,360f))
    }
    @Test fun abbreviatedMetrics(){
        assertEquals("—",compactCount(null))
        assertEquals("8935",compactCount(8935))
        assertEquals("78.5万",compactCount(785680))
        assertEquals("1亿",compactCount(100000000))
        assertEquals("785 680",readableCount(785680))
    }
}

