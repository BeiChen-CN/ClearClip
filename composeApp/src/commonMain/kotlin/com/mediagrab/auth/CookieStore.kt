package com.mediagrab.auth

import com.mediagrab.model.PlatformSession
import com.mediagrab.model.PlatformType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

interface CookieStore {
    val sessions: StateFlow<Map<PlatformType, PlatformSession>>
    fun getSession(platform: PlatformType): PlatformSession?
    fun saveSession(session: PlatformSession)
    fun clearSession(platform: PlatformType)
}

class InMemoryCookieStore : CookieStore {
    private val _sessions = MutableStateFlow<Map<PlatformType, PlatformSession>>(emptyMap())
    override val sessions: StateFlow<Map<PlatformType, PlatformSession>> = _sessions.asStateFlow()

    override fun getSession(platform: PlatformType): PlatformSession? = _sessions.value[platform]

    override fun saveSession(session: PlatformSession) {
        _sessions.value = _sessions.value + (session.platform to session)
    }

    override fun clearSession(platform: PlatformType) {
        _sessions.value = _sessions.value - platform
    }
}

object CookieUtils {
    /**
     * Parses a raw Cookie header string (e.g. "SESSDATA=abc; bili_jct=xyz") into key-value pairs.
     */
    fun parseCookieHeader(raw: String): Map<String, String> {
        val cleaned = raw.trim().removePrefix("Cookie:").removePrefix("cookie:").trim()
        if (cleaned.isBlank()) return emptyMap()
        val result = linkedMapOf<String, String>()
        cleaned.split(";").forEach { part ->
            val idx = part.indexOf('=')
            if (idx > 0) {
                val key = part.substring(0, idx).trim()
                val value = part.substring(idx + 1).trim()
                if (key.isNotEmpty() && value.isNotEmpty()) {
                    result[key] = value
                }
            }
        }
        return result
    }

    /**
     * Extracts name=value pairs from HTTP Set-Cookie response headers.
     */
    fun parseSetCookieHeaders(headers: List<String>): Map<String, String> {
        val result = linkedMapOf<String, String>()
        for (header in headers) {
            val firstSegment = header.substringBefore(';').trim()
            val idx = firstSegment.indexOf('=')
            if (idx > 0) {
                val name = firstSegment.substring(0, idx).trim()
                val value = firstSegment.substring(idx + 1).trim()
                if (name.isNotEmpty() && value.isNotEmpty()) {
                    result[name] = value
                }
            }
        }
        return result
    }
}
