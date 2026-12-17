package com.github.kr328.clash.design.store

import android.content.Context
import java.security.MessageDigest

// Only store fingerprints scoped to the profile. Recent selections expire with the process.
class ProxyBookmarks(context: Context, private val profile: String) {
    private val preferences = context.getSharedPreferences("cmod_favorites", Context.MODE_PRIVATE)
    private val stars = preferences.getStringSet(profile, emptySet()).orEmpty().toMutableSet()
    private val fingerprints = mutableMapOf<String, String>()
    private val digest = MessageDigest.getInstance("SHA-256")

    private fun id(name: String) = fingerprints.getOrPut(name) {
        android.util.Base64.encodeToString(digest.digest("$profile:$name".toByteArray()), android.util.Base64.NO_WRAP)
    }

    fun starred(name: String) = id(name) in stars
    fun toggle(name: String) {
        val key = id(name)
        if (!stars.add(key)) stars.remove(key)
        preferences.edit().putStringSet(profile, stars.toSet()).apply()
    }

    fun rank(name: String) = recent.indexOf("$profile:${id(name)}")
    fun remember(name: String) {
        val key = "$profile:${id(name)}"
        recent.remove(key)
        recent.add(0, key)
        if (recent.size > 50) recent.removeAt(recent.lastIndex)
    }

    companion object {
        private val recent = mutableListOf<String>()

        fun clearProfile(context: Context, profile: String) {
            context.getSharedPreferences("cmod_favorites", Context.MODE_PRIVATE)
                .edit().remove(profile).apply()
            recent.removeAll { it.startsWith("$profile:") }
        }
    }
}
