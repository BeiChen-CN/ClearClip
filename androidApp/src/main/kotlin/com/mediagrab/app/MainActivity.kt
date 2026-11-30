package com.mediagrab.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.mediagrab.auth.AndroidCookieStore
import com.mediagrab.download.AndroidDownloadScheduler
import com.mediagrab.download.MediaDownloadWorker
import com.mediagrab.parser.AndroidParseHistoryStore
import com.mediagrab.ui.AndroidAppSettingsStore
import com.mediagrab.ui.MediaGrabApp
import com.mediagrab.ui.components.enableMediaGrabEdgeToEdge

class MainActivity : ComponentActivity() {
    companion object {
        const val ACTION_PARSE_CLIPBOARD = "com.mediagrab.action.PARSE_CLIPBOARD"
        const val EXTRA_PARSE_CLIPBOARD = "parse_clipboard"
    }

    private var sharedTextState by mutableStateOf<String?>(null)
    private var requestedTabState by mutableStateOf<Int?>(null)
    private var clipboardTriggerKeyState by mutableStateOf(0)

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { _ -> }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableMediaGrabEdgeToEdge()
        super.onCreate(savedInstanceState)
        com.mediagrab.parser.AndroidAppContextHolder.init(applicationContext)
        requestNotificationPermissionIfNeeded()
        handleIncomingIntent(intent)

        val cookieStore = AndroidCookieStore(applicationContext)
        val settingsStore = AndroidAppSettingsStore(applicationContext)
        val downloadScheduler = AndroidDownloadScheduler(applicationContext)
        val historyStore = AndroidParseHistoryStore(applicationContext)

        setContent {
            MediaGrabApp(
                cookieStore = cookieStore,
                settingsStore = settingsStore,
                downloadScheduler = downloadScheduler,
                historyStore = historyStore,
                initialSharedText = sharedTextState,
                requestedTabIndex = requestedTabState,
                onRequestedTabHandled = { requestedTabState = null },
                clipboardTriggerKey = clipboardTriggerKeyState
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            sharedTextState = intent.getStringExtra(Intent.EXTRA_TEXT)
            requestedTabState = 0
        }
        val tab = intent.getIntExtra(MediaDownloadWorker.EXTRA_OPEN_TAB, -1)
        if (tab in 0..2) {
            requestedTabState = tab
        }
        val shouldParseClipboard = intent.action == ACTION_PARSE_CLIPBOARD ||
            intent.getBooleanExtra(EXTRA_PARSE_CLIPBOARD, false) ||
            intent.getStringExtra(EXTRA_PARSE_CLIPBOARD) == "true"
        if (shouldParseClipboard) {
            requestedTabState = 0
            clipboardTriggerKeyState += 1
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
