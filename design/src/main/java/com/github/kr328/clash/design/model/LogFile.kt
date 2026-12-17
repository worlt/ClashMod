package com.github.kr328.clash.design.model

import android.content.Context
import com.github.kr328.clash.common.compat.preferredLocale
import java.text.SimpleDateFormat
import java.util.Date

data class LogFile(val fileName: String, val date: Date) {
    fun displayTime(context: Context): String {
        val locale = context.resources.configuration.preferredLocale
        val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, "MMMdHHmmss")
        return SimpleDateFormat(pattern, locale).format(date)
    }

    companion object {
        private val REGEX_FILE = Regex("""clash-([0-9]+)\.log""")
        private const val FORMAT_FILE_NAME = "clash-%d.log"

        fun parseFromFileName(fileName: String): LogFile? {
            val timestamp = REGEX_FILE.matchEntire(fileName)?.groupValues?.get(1)?.toLongOrNull()
                ?: return null
            return LogFile(fileName, Date(timestamp))
        }

        fun generate(): LogFile {
            val current = Date()
            val fileName = FORMAT_FILE_NAME.format(java.util.Locale.ROOT, current.time)

            return LogFile(fileName, current)
        }
    }
}
