package com.mediagrab.auth

import android.content.Context
import android.content.SharedPreferences
import com.mediagrab.model.PlatformSession
import com.mediagrab.model.PlatformType
import com.mediagrab.network.HttpClientFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AndroidCookieStore(context: Context) : CookieStore {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("mediagrab_sessions", Context.MODE_PRIVATE)
    private val json = HttpClientFactory.sharedJson

    private val _sessions = MutableStateFlow(loadAll())
    override val sessions: StateFlow<Map<PlatformType, PlatformSession>> = _sessions.asStateFlow()

    override fun getSession(platform: PlatformType): PlatformSession? = _sessions.value[platform]

    override fun saveSession(session: PlatformSession) {
        val withTimestamp = if (session.updatedAtEpochMs == 0L) {
            session.copy(updatedAtEpochMs = System.currentTimeMillis())
        } else {
            session
        }
        prefs.edit()
            .putString(session.platform.name, json.encodeToString(PlatformSession.serializer(), withTimestamp))
            .apply()
        _sessions.value = _sessions.value + (session.platform to withTimestamp)
    }

    override fun clearSession(platform: PlatformType) {
        prefs.edit().remove(platform.name).apply()
        _sessions.value = _sessions.value - platform
    }

    private fun loadAll(): Map<PlatformType, PlatformSession> {
        val map = linkedMapOf<PlatformType, PlatformSession>()
        PlatformType.entries.forEach { platform ->
            val raw = prefs.getString(platform.name, null) ?: return@forEach
            runCatching {
                json.decodeFromString(PlatformSession.serializer(), raw)
            }.onSuccess { session ->
                map[platform] = session
            }
        }
        return map
    }
}
