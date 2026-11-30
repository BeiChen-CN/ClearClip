package com.mediagrab.parser

import com.mediagrab.model.ParsedMedia
import com.mediagrab.model.PlatformSession
import com.mediagrab.model.PlatformType

interface WebSniffer {
    suspend fun sniffVideo(
        platform: PlatformType,
        mediaId: String,
        targetUrl: String,
        userAgent: String,
        session: PlatformSession?
    ): ParsedMedia?
}

object NoOpWebSniffer : WebSniffer {
    override suspend fun sniffVideo(
        platform: PlatformType,
        mediaId: String,
        targetUrl: String,
        userAgent: String,
        session: PlatformSession?
    ): ParsedMedia? = null
}

expect fun createPlatformWebSniffer(): WebSniffer
