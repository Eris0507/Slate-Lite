package dev.slate

import org.junit.Assert.*
import org.junit.Test

class EntryTest {
    @Test fun homeUsesFixedOrigin(){
        assertEquals("https://jable.tv/",WebPages.listUrl(Filter("home"),"").toString())
    }
    @Test fun rejectExternalVideoId(){
        assertThrows(IllegalArgumentException::class.java){WebPages.video("https://example.org/")}
    }
}
