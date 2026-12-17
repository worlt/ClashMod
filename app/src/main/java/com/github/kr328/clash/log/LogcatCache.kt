package com.github.kr328.clash.log

import androidx.collection.CircularArray
import com.github.kr328.clash.core.model.LogMessage
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class LogcatCache {
    data class Snapshot(val messages: List<LogMessage>, val total: Long, val appended: Int)

    private val array = CircularArray<LogMessage>(CAPACITY)
    private val lock = Mutex()
    private var total = 0L

    suspend fun append(msg: LogMessage) = lock.withLock {
        if (array.size() >= CAPACITY) array.removeFromStart(1)
        array.addLast(msg)
        total += 1
    }

    // Each viewer owns its cursor. Returning to the page starts with a full window.
    suspend fun snapshot(after: Long?): Snapshot? = lock.withLock {
        if (after == total) return@withLock null
        val count = array.size()
        val appended = if (after == null || after !in 0..total) count
            else minOf(total - after, count.toLong()).toInt()
        Snapshot(List(count) { array[it] }, total, appended)
    }

    companion object {
        const val CAPACITY = 128
    }
}
