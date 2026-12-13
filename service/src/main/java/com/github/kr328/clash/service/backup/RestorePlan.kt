package com.github.kr328.clash.service.backup

import com.github.kr328.clash.core.model.ConfigurationOverride
import com.github.kr328.clash.service.model.Profile
import kotlinx.serialization.Serializable

@Serializable
data class RestorePlan(
    val version: Int = 1,
    val existing: List<RestoreSnapshot>,
    val additions: List<RestoreAddition>,
    val names: Map<String, String>,
    val activeUuid: String?,
    val configurationOverride: ConfigurationOverride?,
    val originalOverride: ConfigurationOverride,
)

@Serializable
data class RestoreSnapshot(val profile: Profile, val digest: String)

@Serializable
data class RestoreAddition(
    val uuid: String,
    val name: String,
    val remote: Boolean,
    val source: String,
    val interval: Long,
    val ageSecretKey: String?,
)
