package com.github.kr328.clash.log

import android.content.Context
import com.github.kr328.clash.core.model.LogMessage
import com.github.kr328.clash.design.model.LogFile
import com.github.kr328.clash.util.logsDir
import java.io.BufferedReader
import java.io.FileReader
import java.util.*

class LogcatReader(context: Context, file: LogFile) : AutoCloseable {
    private val reader = BufferedReader(FileReader(context.logsDir.resolve(file.fileName)))

    override fun close() {
        reader.close()
    }

    fun readAll(): List<LogMessage> {
        var lastTime = Date(0)
        return reader.lineSequence()
            .map { it.trim() }
            .filter { !it.startsWith("#") }
            .map {
                val fields = it.split(":", limit = 3)
                val timestamp = fields.getOrNull(0)?.toLongOrNull()
                val time = timestamp?.let(::Date) ?: lastTime
                val level = fields.getOrNull(1)
                    ?.let { value -> runCatching { LogMessage.Level.valueOf(value) }.getOrNull() }
                val message = if (timestamp != null && level != null && fields.size == 3) {
                    fields[2]
                } else {
                    // Keep readable legacy or damaged lines instead of rejecting the whole file.
                    fields.joinToString(":")
                }
                lastTime = time
                LogMessage(level ?: LogMessage.Level.Warning, message, time)
            }
            .toList()
    }
}
