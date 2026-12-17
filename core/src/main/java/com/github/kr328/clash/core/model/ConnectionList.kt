package com.github.kr328.clash.core.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class ConnectionList(val count: Int, val rows: List<Row> = emptyList()) {
    @Serializable
    data class Row(val app: String, val host: String, val route: String)

    companion object {
        fun decode(value: String): ConnectionList? = try {
            Json.decodeFromString(serializer(), value).takeIf { it.count >= it.rows.size && it.rows.size <= 24 }
        } catch (_: IllegalArgumentException) {
            null
        }
    }
}
