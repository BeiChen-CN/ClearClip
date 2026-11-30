package com.mediagrab.ui

import android.content.Context
import com.mediagrab.network.HttpClientFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AndroidAppSettingsStore(context: Context) : AppSettingsStore {
    private val prefs = context.applicationContext.getSharedPreferences("mediagrab_prefs", Context.MODE_PRIVATE)
    private val json = HttpClientFactory.sharedJson
    private val key = "app_settings_json"

    private val _settings = MutableStateFlow(load())
    override val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    override fun update(transform: (AppSettings) -> AppSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        prefs.edit().putString(key, json.encodeToString(AppSettings.serializer(), next)).apply()
    }

    private fun load(): AppSettings {
        val raw = prefs.getString(key, null) ?: return AppSettings()
        return runCatching {
            json.decodeFromString(AppSettings.serializer(), raw)
        }.getOrElse { AppSettings() }
    }
}
