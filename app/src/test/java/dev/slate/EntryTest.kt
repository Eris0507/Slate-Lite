package dev.slate

import org.junit.Assert.*
import org.junit.Test

class EntryTest {
    @Test fun exactSite(){assertTrue(validAddress("https://jable.tv/"))}
    @Test fun rejectNearMatches(){
        for(q in listOf("","jable.tv","https://jable.tv","http://jable.tv/","https://jable.tv/ ","https://jable.tv.evil/","https://jable.tv/?q=1"))
            assertFalse(validAddress(q))
    }
}
