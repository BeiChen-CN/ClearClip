package com.mediagrab.parser

import android.content.Context
import com.mediagrab.model.ParsedMedia
import com.mediagrab.network.HttpClientFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.builtins.ListSerializer

class AndroidParseHistoryStore(context: Context) : ParseHistoryStore {
    private val prefs = context.applicationContext.getSharedPreferences("mediagrab_prefs", Context.MODE_PRIVATE)
    private val json = HttpClientFactory.sharedJson
    private val listSerializer = ListSerializer(ParsedMedia.serializer())
    private val key = "parse_history_json"

    private val _history = MutableStateFlow(load())
    override val history: StateFlow<List<ParsedMedia>> = _history.asStateFlow()

    override fun record(media: ParsedMedia, maxCount: Int) {
        val cap = maxCount.coerceIn(5, 100)
        val filtered = _history.value.filterNot {
            it.mediaId == media.mediaId && it.platform == media.platform
        }
        val next = (listOf(media) + filtered).take(cap)
        _history.value = next
        save(next)
    }

    override fun remove(mediaId: String) {
        val next = _history.value.filterNot { it.mediaId == mediaId }
        _history.value = next
        save(next)
    }

    override fun clear() {
        _history.value = emptyList()
        prefs.edit().remove(key).apply()
    }

    private fun save(items: List<ParsedMedia>) {
        prefs.edit().putString(key, json.encodeToString(listSerializer, items)).apply()
    }

    private fun load(): List<ParsedMedia> {
        val raw = prefs.getString(key, null) ?: return emptyList()
        return runCatching {
            json.decodeFromString(listSerializer, raw)
        }.getOrElse { emptyList() }
    }
}
