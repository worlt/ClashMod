package com.github.kr328.clash.design.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LogFileTest {
    @Test fun generatedNameRoundTrips() {
        val file = LogFile.generate()
        assertEquals(file, LogFile.parseFromFileName(file.fileName))
    }

    @Test fun invalidNamesAreSkipped() {
        for (name in listOf("clash-12xlog", "clash-12/log", "clash-9223372036854775808.log")) {
            assertNull(name, LogFile.parseFromFileName(name))
        }
    }
}
