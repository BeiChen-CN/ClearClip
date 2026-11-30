package com.mediagrab.parser

import com.mediagrab.model.ParsedMedia
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

interface ParseHistoryStore {
    val history: StateFlow<List<ParsedMedia>>
    fun record(media: ParsedMedia, maxCount: Int)
    fun remove(mediaId: String)
    fun clear()
}

class InMemoryParseHistoryStore : ParseHistoryStore {
    private val _history = MutableStateFlow<List<ParsedMedia>>(emptyList())
    override val history: StateFlow<List<ParsedMedia>> = _history.asStateFlow()

    override fun record(media: ParsedMedia, maxCount: Int) {
        val cap = maxCount.coerceIn(5, 100)
        val filtered = _history.value.filterNot {
            it.mediaId == media.mediaId && it.platform == media.platform
        }
        _history.value = (listOf(media) + filtered).take(cap)
    }

    override fun remove(mediaId: String) {
        _history.value = _history.value.filterNot { it.mediaId == mediaId }
    }

    override fun clear() {
        _history.value = emptyList()
    }
}
