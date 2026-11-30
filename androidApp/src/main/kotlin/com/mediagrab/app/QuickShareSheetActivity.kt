package com.mediagrab.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.mediagrab.auth.AndroidCookieStore
import com.mediagrab.download.AndroidDownloadScheduler
import com.mediagrab.parser.AndroidAppContextHolder
import com.mediagrab.parser.AndroidParseHistoryStore
import com.mediagrab.ui.AndroidAppSettingsStore
import com.mediagrab.ui.QuickShareSheetHost
import com.mediagrab.ui.components.enableMediaGrabEdgeToEdge

/**
 * Translucent quick-download sheet Activity (inspired by YTDLnis), allowing one-tap
 * link parsing & queuing directly over external apps without full app transition.
 */
class QuickShareSheetActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableMediaGrabEdgeToEdge()
        super.onCreate(savedInstanceState)
        AndroidAppContextHolder.init(applicationContext)

        val sharedText = intent?.getStringExtra(Intent.EXTRA_TEXT).orEmpty().trim()
        if (sharedText.isBlank()) {
            finish()
            return
        }

        val cookieStore = AndroidCookieStore(applicationContext)
        val settingsStore = AndroidAppSettingsStore(applicationContext)
        val scheduler = AndroidDownloadScheduler(applicationContext)
        val historyStore = AndroidParseHistoryStore(applicationContext)

        setContent {
            QuickShareSheetHost(
                sharedText = sharedText,
                cookieStore = cookieStore,
                settingsStore = settingsStore,
                downloadScheduler = scheduler,
                historyStore = historyStore,
                onOpenMain = {
                    startActivity(
                        Intent(this@QuickShareSheetActivity, MainActivity::class.java).apply {
                            action = Intent.ACTION_SEND
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, sharedText)
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                        }
                    )
                    finish()
                },
                onClose = { finish() }
            )
        }
    }
}
