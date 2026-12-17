package com.github.kr328.clash.log

import com.github.kr328.clash.core.model.LogMessage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Date

class LogcatCacheTest {
    @Test fun rollingWindowAndIndependentViewers() = runBlocking {
        val cache = LogcatCache()
        suspend fun add(index: Int) = cache.append(LogMessage(LogMessage.Level.Info, "$index", Date(0)))
        assertEquals(0, cache.snapshot(null)!!.appended)
        repeat(128) { add(it) }
        val first = cache.snapshot(null)!!
        assertEquals(128, first.appended)
        assertNull(cache.snapshot(first.total))
        repeat(7) { add(128 + it) }
        val update = cache.snapshot(first.total)!!
        assertEquals(7, update.appended)
        assertEquals(135L, update.total)
        assertEquals((7..134).map { it.toString() }, update.messages.map { it.message })
        assertEquals(128, cache.snapshot(null)!!.appended)
        assertEquals(update, cache.snapshot(first.total))
        repeat(300) { add(135 + it) }
        val burst = cache.snapshot(update.total)!!
        assertEquals(128, burst.appended)
        assertEquals("307", burst.messages.first().message)
        assertEquals("434", burst.messages.last().message)
    }
}
