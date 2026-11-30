package com.mediagrab.download

import android.content.Context
import com.mediagrab.model.DownloadStatus
import com.mediagrab.model.DownloadTask
import com.mediagrab.network.HttpClientFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.builtins.ListSerializer

/**
 * Process-wide SharedPreferences-backed store so WorkManager workers and UI observe the same task list.
 */
object AndroidDownloadTaskStore {
    private const val PREF_NAME = "mediagrab_downloads"
    private const val KEY_TASKS = "tasks_json"

    private val json = HttpClientFactory.sharedJson
    private val listSerializer = ListSerializer(DownloadTask.serializer())
    private val lock = Any()
    private val _tasks = MutableStateFlow<List<DownloadTask>>(emptyList())
    @Volatile
    private var initialized = false

    fun tasks(context: Context): StateFlow<List<DownloadTask>> {
        ensureInit(context)
        return _tasks.asStateFlow()
    }

    fun getTask(context: Context, taskId: String): DownloadTask? {
        ensureInit(context)
        return _tasks.value.firstOrNull { it.id == taskId }
    }

    fun upsert(context: Context, task: DownloadTask) {
        synchronized(lock) {
            ensureInit(context)
            val current = _tasks.value.toMutableList()
            val idx = current.indexOfFirst { it.id == task.id }
            if (idx >= 0) {
                current[idx] = task
            } else {
                current.add(0, task)
            }
            persistLocked(context, current)
        }
    }

    fun update(context: Context, taskId: String, transform: (DownloadTask) -> DownloadTask) {
        synchronized(lock) {
            ensureInit(context)
            val updated = _tasks.value.map { if (it.id == taskId) transform(it) else it }
            persistLocked(context, updated)
        }
    }

    fun removeFinished(context: Context) {
        synchronized(lock) {
            ensureInit(context)
            val filtered = _tasks.value.filterNot {
                it.status == DownloadStatus.COMPLETED || it.status == DownloadStatus.CANCELLED
            }
            persistLocked(context, filtered)
        }
    }

    private fun ensureInit(context: Context) {
        if (initialized) return
        synchronized(lock) {
            if (initialized) return
            val prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            val raw = prefs.getString(KEY_TASKS, null)
            if (!raw.isNullOrBlank()) {
                runCatching { json.decodeFromString(listSerializer, raw) }
                    .onSuccess { _tasks.value = it }
            }
            initialized = true
        }
    }

    private fun persistLocked(context: Context, list: List<DownloadTask>) {
        _tasks.value = list
        val prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_TASKS, json.encodeToString(listSerializer, list)).apply()
    }
}
