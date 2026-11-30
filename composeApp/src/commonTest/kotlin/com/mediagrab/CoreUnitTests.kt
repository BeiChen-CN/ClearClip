package com.mediagrab

import com.mediagrab.auth.CookieUtils
import com.mediagrab.auth.LongVideoAuthClient
import com.mediagrab.download.InMemoryDownloadScheduler
import com.mediagrab.model.AudioTrackOption
import com.mediagrab.model.DownloadMediaKind
import com.mediagrab.model.DownloadStatus
import com.mediagrab.model.DownloadTask
import com.mediagrab.model.ParsedMedia
import com.mediagrab.model.PlatformType
import com.mediagrab.model.StreamDeliveryKind
import com.mediagrab.model.VideoStreamOption
import com.mediagrab.network.GitHubUpdateChecker
import com.mediagrab.network.HttpClientFactory
import com.mediagrab.network.UpdateCheckResult
import com.mediagrab.parser.AcFunExtractor
import com.mediagrab.parser.BilibiliExtractor
import com.mediagrab.parser.DouyinExtractor
import com.mediagrab.parser.GlobalSocialExtractor
import com.mediagrab.parser.KuaishouExtractor
import com.mediagrab.parser.LinkRouter
import com.mediagrab.parser.LongVideoAndDramaExtractor
import com.mediagrab.parser.ParseFailureCategory
import com.mediagrab.parser.SmartMediaAiAssistant
import com.mediagrab.parser.TikTokExtractor
import com.mediagrab.parser.WbiSigner
import com.mediagrab.parser.WeChatMpExtractor
import com.mediagrab.parser.XTwitterExtractor
import com.mediagrab.parser.XiaohongshuExtractor
import com.mediagrab.parser.YouTubeExtractor
import com.mediagrab.parser.classifyParseFailure
import com.mediagrab.ui.AppBrand
import com.mediagrab.ui.AppColorSpec
import com.mediagrab.ui.AppLanguage
import com.mediagrab.ui.AppPaletteStyle
import com.mediagrab.ui.AppSettings
import com.mediagrab.ui.ArchiveFolderMode
import com.mediagrab.ui.FilenameFormat
import com.mediagrab.ui.NotificationStyleMode
import com.mediagrab.ui.PlatformRuleProfile
import com.mediagrab.ui.PreferredQuality
import com.mediagrab.ui.ProxyType
import com.mediagrab.ui.UiStyle
import com.mediagrab.ui.formatFilenameFromTemplate
import com.mediagrab.ui.stringsForLanguage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CoreUnitTests {
    @Test
    fun parseCookieHeaderExtractsPairs() {
        val parsed = CookieUtils.parseCookieHeader("Cookie: SESSDATA=abc123; bili_jct=xyz; DedeUserID=42")
        assertEquals("abc123", parsed["SESSDATA"])
        assertEquals("xyz", parsed["bili_jct"])
        assertEquals("42", parsed["DedeUserID"])
    }

    @Test
    fun parseSetCookieHeadersExtractsCookieNames() {
        val parsed = CookieUtils.parseSetCookieHeaders(
            listOf(
                "SESSDATA=token_val; Path=/; Domain=.bilibili.com; HttpOnly",
                "bili_jct=csrf_val; Path=/; Secure"
            )
        )
        assertEquals("token_val", parsed["SESSDATA"])
        assertEquals("csrf_val", parsed["bili_jct"])
    }

    @Test
    fun linkRouterExtractsSupportedPlatforms() {
        val dy = LinkRouter.route("4.12 复制打开抖音，看看【测试】 https://v.douyin.com/iRNBxyz/ 123")
        assertEquals(PlatformType.DOUYIN, dy?.platform)
        assertEquals("https://v.douyin.com/iRNBxyz/", dy?.rawUrl)

        val bili = LinkRouter.route("【视频】 https://www.bilibili.com/video/BV1xx411c7mD/")
        assertEquals(PlatformType.BILIBILI, bili?.platform)

        val ks = LinkRouter.route("快手分享 https://v.kuaishou.com/abc123 复制此消息")
        assertEquals(PlatformType.KUAISHOU, ks?.platform)

        val xhsCn = LinkRouter.route("唉 适可萌止吧！ https://xhslink.cn/o/4sQLroR7izY 复制一下这行字，然后打开【小红书】看笔记。")
        assertEquals(PlatformType.XIAOHONGSHU, xhsCn?.platform)
        assertEquals("https://xhslink.cn/o/4sQLroR7izY", xhsCn?.rawUrl)
        val xhs = LinkRouter.route("小红书笔记 http://xhslink.com/a/xyz123，复制本条信息打开")
        assertEquals(PlatformType.XIAOHONGSHU, xhs?.platform)
        assertEquals("http://xhslink.com/a/xyz123", xhs?.rawUrl)
        val dyTight = LinkRouter.route("https://v.douyin.com/iRNBxyz/复制打开抖音")
        assertEquals("https://v.douyin.com/iRNBxyz/", dyTight?.rawUrl)
        val xhsExplore = LinkRouter.route("https://www.xiaohongshu.com/explore/65abcdef00000000")
        assertEquals(PlatformType.XIAOHONGSHU, xhsExplore?.platform)

        assertNull(LinkRouter.route("没有链接的文本"))
    }

    @Test
    fun linkRouterExtractsDistinctMultiPlatformBatchLinks() {
        val batch = """
            第一条 https://v.douyin.com/iRNBxyz/ 复制打开抖音
            第二条 https://xhslink.cn/o/4sQLroR7izY 小红书笔记
            重复第一条 https://v.douyin.com/iRNBxyz/
            第三条 https://www.bilibili.com/video/BV1xx411c7mD/
        """.trimIndent()
        val routes = LinkRouter.routeAll(batch)
        assertEquals(3, routes.size)
        assertEquals(PlatformType.DOUYIN, routes[0].platform)
        assertEquals(PlatformType.XIAOHONGSHU, routes[1].platform)
        assertEquals(PlatformType.BILIBILI, routes[2].platform)
    }

    @Test
    fun wbiSignerProducesStandardMd5AndWRid() {
        assertEquals("900150983cd24fb0d6963f7d28e17f72", WbiSigner.md5Hex("abc"))
        val imgKey = WbiSigner.extractKeyFromUrl("https://i0.hdslb.com/bfs/wbi/7cd084941338484aae1ad9425b84077c.png")
        val subKey = WbiSigner.extractKeyFromUrl("https://i0.hdslb.com/bfs/wbi/4932caff0ff746eab6f01bf08b70ac45.png")
        assertEquals("ea1db124af3c7062474693fa704f4ff8", WbiSigner.getMixinKey(imgKey, subKey))

        val signed = WbiSigner.signParams(
            params = mapOf("foo" to "114", "bar" to "514", "zab" to "1919810!*"),
            imgKey = imgKey,
            subKey = subKey,
            wtsSeconds = 1702204169L
        )
        assertEquals("1919810", signed["zab"])
        assertEquals("1702204169", signed["wts"])
        assertEquals("8f6f2b5b3d485fe1886cec6a0be8c5d4", signed["w_rid"])
    }

    @Test
    fun douyinExtractorStripsWatermarkFromRouterData() {
        val html = """
            <html><script>window._ROUTER_DATA = {
              "loaderData": {
                "video_(id)/page": {
                  "videoInfoRes": {
                    "item_list": [{
                      "desc": "测试无水印视频",
                      "author": {"nickname": "测试作者"},
                      "video": {
                        "cover": {"url_list": ["https://example.com/cover.jpg"]},
                        "play_addr": {
                          "width": 1080,
                          "height": 1920,
                          "url_list": ["https://aweme.snssdk.com/aweme/v1/playwm/?video_id=123&ratio=1080p"]
                        }
                      }
                    }]
                  }
                }
              }
            }</script></html>
        """.trimIndent()

        val extractor = DouyinExtractor(HttpClientFactory.create())
        val parsed = extractor.parseFromShareHtml("731234567890", html)
        assertEquals(PlatformType.DOUYIN, parsed.platform)
        assertEquals("测试无水印视频", parsed.title)
        assertEquals("测试作者", parsed.author)
        assertTrue(parsed.streams.isNotEmpty())
        val streamUrl = parsed.streams.first().videoUrl
        assertFalse("playwm" in streamUrl)
        assertTrue("/play/" in streamUrl)
    }

    @Test
    fun kuaishouExtractorParsesGraphQlAndApolloFallback() {
        val extractor = KuaishouExtractor(HttpClientFactory.create())
        val graphJson = """
            {
              "data": {
                "visionVideoDetail": {
                  "author": {"name": "快手达人"},
                  "photo": {
                    "id": "3xabc",
                    "caption": "风景测试",
                    "coverUrl": "https://cdn.example.com/c.jpg",
                    "photoUrl": "https://cdn.example.com/video.mp4"
                  }
                }
              }
            }
        """.trimIndent()
        val parsedGraph = extractor.parseGraphQlResponse("3xabc", graphJson)
        assertNotNull(parsedGraph)
        assertEquals("风景测试", parsedGraph.title)
        assertEquals("快手达人", parsedGraph.author)
        assertEquals("https://cdn.example.com/video.mp4", parsedGraph.streams.first().videoUrl)

        val apolloHtml = """
            <html><script>window.__APOLLO_STATE__={"defaultClient":{"VisionVideoDetailPhoto:3xxyz":{"caption":"HTML回退","photoUrl":"https://cdn.example.com/apollo.mp4"}}};</script></html>
        """.trimIndent()
        val parsedHtml = extractor.parseFromHtmlState("3xxyz", apolloHtml)
        assertEquals("HTML回退", parsedHtml.title)
        assertEquals("https://cdn.example.com/apollo.mp4", parsedHtml.streams.first().videoUrl)

        val mobileHtml = """
            <html><script>window.INIT_STATE={"mp4Url":"https://cdn.example.com/mobile.mp4","caption":"移动端"};</script></html>
        """.trimIndent()
        val parsedMobile = extractor.parseFromHtmlState("3xm", mobileHtml)
        assertEquals("https://cdn.example.com/mobile.mp4", parsedMobile.streams.first().videoUrl)
    }

    @Test
    fun bilibiliExtractorParsesInitialStateFromVideoHtml() {
        val html = """
            <html><script>window.__INITIAL_STATE__={"videoData":{"bvid":"BV1xx411c7mD","title":"字幕君交流场所","pic":"https://i0.hdslb.com/cover.jpg","cid":62131,"owner":{"name":"UP主"},"pages":[{"cid":62131,"page":1,"part":"P1"}]}};(function(){var s;})();</script></html>
        """.trimIndent()
        val extractor = BilibiliExtractor(HttpClientFactory.create())
        val info = extractor.parseInitialStateFromHtml(html, pageIndex = 1, fallbackId = "BV1xx411c7mD")
        assertNotNull(info)
        assertEquals("BV1xx411c7mD", info.bvid)
        assertEquals("字幕君交流场所", info.title)
        assertEquals("UP主", info.author)
        assertEquals(62131L, info.cid)
    }

    @Test
    fun xiaohongshuExtractorParsesInitialStateStreams() {
        val html = """
            <html><script>window.__INITIAL_STATE__={"note":{"currentNoteId":"66aabbcc","noteDetailMap":{"66aabbcc":{"note":{"title":"春日露营vlog","desc":"无水印测试","user":{"nickname":"露营君"},"extra":undefined,"imageList":[{"urlDefault":"https://sns-img-qc.xhscdn.com/cover.jpg"}],"video":{"consumer":{"originVideoKey":"stream/110/258/orig.mp4"},"media":{"stream":{"h264":[{"masterUrl":"https://sns-video-bd.xhscdn.com/h264_1080.mp4","width":1080,"height":1920,"streamDesc":"1080P"}]}}}}}}}};</script></html>
        """.trimIndent()

        val extractor = XiaohongshuExtractor(HttpClientFactory.create())
        val parsed = extractor.parseFromInitialStateHtml("66aabbcc", html)
        assertEquals(PlatformType.XIAOHONGSHU, parsed.platform)
        assertEquals("春日露营vlog", parsed.title)
        assertEquals("露营君", parsed.author)
        assertEquals("https://sns-img-qc.xhscdn.com/cover.jpg", parsed.coverUrl)
        assertEquals(2, parsed.streams.size)
        assertEquals("https://sns-video-bd.xhscdn.com/h264_1080.mp4", parsed.streams[0].videoUrl)
        assertEquals("https://sns-video-bd.xhscdn.com/stream/110/258/orig.mp4", parsed.streams[1].videoUrl)
    }

    @Test
    fun appSettingsRoundTripsThemeBlurAndGesturePreferences() {
        val original = AppSettings(
            appLanguage = AppLanguage.ZH_TW,
            enableMonet = true,
            monetKeyColorArgb = 0xFFFF9800L,
            paletteStyle = AppPaletteStyle.EXPRESSIVE,
            colorSpec = AppColorSpec.SPEC_2025,
            enableTopBarBlur = true,
            topBarBlurRadius = 28,
            enableBottomBarBlur = true,
            bottomBarBlurRadius = 32,
            enableDynamicCardGlow = true,
            enablePageSwipeGesture = false,
            enableSwipeBackGesture = true,
            notificationStyle = NotificationStyleMode.FOCUS,
            autoClearNotificationMinutes = 5,
            platformProfiles = mapOf(
                PlatformType.BILIBILI to PlatformRuleProfile(
                    preferredQuality = PreferredQuality.HD_1080,
                    saveCoverImage = true,
                    autoMuxAudio = true,
                    customFilenameFormat = FilenameFormat.AUTHOR_TITLE
                )
            )
        )
        val encoded = HttpClientFactory.sharedJson.encodeToString(AppSettings.serializer(), original)
        val decoded = HttpClientFactory.sharedJson.decodeFromString(AppSettings.serializer(), encoded)
        assertEquals(original, decoded)
        assertEquals(AppLanguage.ZH_TW, decoded.appLanguage)
        assertEquals(PreferredQuality.HD_1080, decoded.effectiveQualityFor(PlatformType.BILIBILI))
        assertEquals(FilenameFormat.AUTHOR_TITLE, decoded.effectiveFilenameFormatFor(PlatformType.BILIBILI))
        assertEquals(PreferredQuality.HIGHEST, decoded.effectiveQualityFor(PlatformType.DOUYIN))
    }

    @Test
    fun appStringsProvideDistinctLocalizedLabels() {
        val cn = stringsForLanguage(AppLanguage.ZH_CN)
        val tw = stringsForLanguage(AppLanguage.ZH_TW)
        val en = stringsForLanguage(AppLanguage.EN)
        assertEquals("下载", cn.tabDownloads)
        assertEquals("下載", tw.tabDownloads)
        assertEquals("Downloads", en.tabDownloads)
        assertEquals("系统设置", cn.settingsTitle)
        assertEquals("系統設定", tw.settingsTitle)
        assertEquals("Settings", en.settingsTitle)
    }

    @Test
    fun schedulerTracksTraceStepsAndBatchActions() {
        val scheduler = InMemoryDownloadScheduler()
        val media = ParsedMedia(
            platform = PlatformType.BILIBILI,
            mediaId = "BV1test",
            title = "Trace Test",
            streams = listOf(VideoStreamOption(id = "s1", label = "1080P", videoUrl = "https://example.com/v.mp4"))
        )
        val task = scheduler.enqueue(media, media.streams.first())
        assertTrue(task.traceSteps.isNotEmpty())
        scheduler.cancelAllActive()
        assertEquals(DownloadStatus.CANCELLED, scheduler.tasks.value.first().status)
        assertTrue(scheduler.tasks.value.first().traceSteps.size >= 2)
        scheduler.retry(task.id)
        assertEquals(DownloadStatus.QUEUED, scheduler.tasks.value.first().status)
        val encoded = HttpClientFactory.sharedJson.encodeToString(DownloadTask.serializer(), scheduler.tasks.value.first())
        val decoded = HttpClientFactory.sharedJson.decodeFromString(DownloadTask.serializer(), encoded)
        assertEquals(scheduler.tasks.value.first().traceSteps, decoded.traceSteps)
    }

    @Test
    fun douyinAndXiaohongshuExtractImageGalleriesLivePhotosAndAudio() {
        val dyHtml = """
            <html><script>window._ROUTER_DATA = {
              "loaderData": {
                "note_(id)/page": {
                  "videoInfoRes": {
                    "item_list": [{
                      "aweme_id": "73999",
                      "desc": "旅行图文轮播",
                      "author": {"nickname": "旅行者"},
                      "music": {"title": "阳光BGM", "play_url": {"url_list": ["https://cdn.example.com/bgm.mp3"]}},
                      "images": [
                        {"url_list": ["https://cdn.example.com/p1.jpg"], "video": {"play_addr": {"url_list": ["https://cdn.example.com/lp1.mp4"]}}},
                        {"url_list": ["https://cdn.example.com/p2.jpg"]}
                      ]
                    }]
                  }
                }
              }
            }</script></html>
        """.trimIndent()
        val dyParsed = DouyinExtractor(HttpClientFactory.create()).parseFromShareHtml("73999", dyHtml)
        assertEquals(2, dyParsed.imageUrls.size)
        assertEquals(1, dyParsed.livePhotos.size)
        assertEquals("https://cdn.example.com/bgm.mp3", dyParsed.audioTrack?.audioUrl)

        val xhsHtml = """
            <html><script>window.__INITIAL_STATE__={"note":{"currentNoteId":"66note","noteDetailMap":{"66note":{"note":{"title":"咖啡图文","user":{"nickname":"咖啡师"},"imageList":[{"urlDefault":"http://sns-img.xhscdn.com/img1.jpg","stream":{"h264":[{"masterUrl":"http://sns-video.xhscdn.com/lp.mp4"}]}},{"urlDefault":"https://sns-img.xhscdn.com/img2.jpg"}]}}}}};</script></html>
        """.trimIndent()
        val xhsParsed = XiaohongshuExtractor(HttpClientFactory.create()).parseFromInitialStateHtml("66note", xhsHtml)
        assertEquals(2, xhsParsed.imageUrls.size)
        assertTrue(xhsParsed.imageUrls.all { it.startsWith("https://") })
        assertEquals(1, xhsParsed.livePhotos.size)
        assertTrue(xhsParsed.streams.isEmpty())
    }

    @Test
    fun bilibiliMultiEpisodesTemplateNamingAndGalleryAudioEnqueue() {
        val html = """
            <html><script>window.__INITIAL_STATE__={"videoData":{"bvid":"BV1multi","title":"合集课程","pic":"https://i0.hdslb.com/c.jpg","cid":111,"owner":{"name":"讲师"},"pages":[{"cid":111,"page":1,"part":"序章"},{"cid":222,"page":2,"part":"进阶"}]}};(function(){var s;})();</script></html>
        """.trimIndent()
        val info = BilibiliExtractor(HttpClientFactory.create()).parseInitialStateFromHtml(html, pageIndex = 1, fallbackId = "BV1multi")
        assertNotNull(info)
        assertEquals(2, info.episodes.size)
        assertEquals("P2 进阶", info.episodes[1].title)

        val formatted = formatFilenameFromTemplate(
            template = "{platform}_{author}_{title}_{quality}_{id}",
            platform = PlatformType.BILIBILI,
            author = "讲师",
            title = "合集课程",
            quality = "1080P",
            mediaId = "BV1multi"
        )
        assertEquals("B站_讲师_合集课程_1080P_BV1multi", formatted)

        val scheduler = InMemoryDownloadScheduler()
        val media = ParsedMedia(
            platform = PlatformType.DOUYIN,
            mediaId = "n1",
            title = "纯图与音频",
            imageUrls = listOf("https://example.com/1.jpg", "https://example.com/2.jpg"),
            audioTrack = AudioTrackOption("原声", "https://example.com/a.m4a")
        )
        val imgTask = scheduler.enqueueImageGallery(media)
        val audTask = scheduler.enqueueAudioOnly(media)
        assertEquals(DownloadMediaKind.IMAGE_GALLERY, imgTask.mediaKind)
        assertEquals(2, imgTask.imageUrls.size)
        assertEquals(DownloadMediaKind.AUDIO_ONLY, audTask.mediaKind)

        val settings = AppSettings(
            uiStyle = UiStyle.COUI,
            archiveFolderMode = ArchiveFolderMode.BY_AUTHOR,
            proxyType = ProxyType.SOCKS,
            proxyHost = "10.0.2.2",
            proxyPort = 10808,
            speedLimitKbps = 4096
        )
        assertEquals("ColorOS 17", UiStyle.COUI.displayName)
        assertEquals(3, UiStyle.entries.size)
        val raw = HttpClientFactory.sharedJson.encodeToString(AppSettings.serializer(), settings)
        val restored = HttpClientFactory.sharedJson.decodeFromString(AppSettings.serializer(), raw)
        assertEquals(settings, restored)
    }

    @Test
    fun expandedColorSpecsAndEightPlatformsRouteAndAiCleanCorrectly() {
        assertEquals(6, AppColorSpec.entries.size)
        assertTrue(AppColorSpec.SPEC_2025_HIGH.isSpec2025)
        assertFalse(AppColorSpec.SPEC_2021.isSpec2025)
        assertEquals(21, PlatformType.entries.size)
        assertEquals(8, PlatformType.entries.count { it.supportsAccountLogin })
        assertEquals(4, PlatformType.entries.count { it.supportsPrimaryAuth })

        val iqiyi = LinkRouter.route("【热播剧】https://www.iqiyi.com/v_19rrabc123.html?vd_source=xyz")
        val youku = LinkRouter.route("https://v.youku.com/v_show/id_XNjAyMzQ1Ng==.html")
        val tencent = LinkRouter.route("https://v.qq.com/x/cover/mzc00200xyz/s0047abc.html")
        val hongguo = LinkRouter.route("红果短剧好看 https://www.novelquickapp.com/detail/74123456")
        assertEquals(PlatformType.IQIYI, iqiyi?.platform)
        assertEquals(PlatformType.YOUKU, youku?.platform)
        assertEquals(PlatformType.TENCENT_VIDEO, tencent?.platform)
        assertEquals(PlatformType.HONGGUO, hongguo?.platform)

        val html = """
            <html><head><title>精选测试短剧 - 红果短剧</title></head>
            <body><script>window.__DATA__={"playInfo":{"url":"https://cdn.example.com/drama/master.m3u8"}};</script></body></html>
        """.trimIndent()
        val parsed = LongVideoAndDramaExtractor(
            client = HttpClientFactory.create(),
            platform = PlatformType.HONGGUO
        ).parseHtmlCandidates(
            mediaId = "hg_7412",
            pageUrl = "https://www.novelquickapp.com/detail/74123456",
            html = html
        )
        assertEquals(PlatformType.HONGGUO, parsed.platform)
        assertEquals("精选测试短剧", parsed.title)
        assertTrue(parsed.streams.any { it.videoUrl == "https://cdn.example.com/drama/master.m3u8" })

        val dirtyCopy = "复制此链接，打开【测试】 https://www.iqiyi.com/v_test.html?utm_source=app&vd_source=123 #短剧"
        val cleaned = SmartMediaAiAssistant.cleanShareTextLocal(dirtyCopy)
        assertEquals("https://www.iqiyi.com/v_test.html", cleaned.cleanedInput)
        val insight = SmartMediaAiAssistant.analyzeMediaLocal(parsed)
        assertTrue(insight.polishedTitle.isNotBlank())
        assertTrue(insight.tags.contains("红果"))

        val longAuth = LongVideoAuthClient(HttpClientFactory.create())
        // Visitor-only cookies must be rejected cleanly (anti-guest auto-login guard)
        assertTrue(longAuth.verifyCapturedWebCookies(PlatformType.HONGGUO, mapOf("ttwid" to "guest_t", "passport_csrf_token" to "abc")).isFailure)
        assertTrue(longAuth.verifyCapturedWebCookies(PlatformType.IQIYI, mapOf("QC005" to "guest_q", "P00003" to "0")).isFailure)
        assertTrue(longAuth.verifyCapturedWebCookies(PlatformType.YOUKU, mapOf("cna" to "guest_c", "isI18n" to "false")).isFailure)
        assertTrue(longAuth.verifyCapturedWebCookies(PlatformType.TENCENT_VIDEO, mapOf("main_login" to "qq")).isFailure)
        // Genuine authenticated session cookies must succeed
        assertTrue(longAuth.verifyCapturedWebCookies(PlatformType.HONGGUO, mapOf("ttwid" to "t", "sessionid" to "real_sid_123")).isSuccess)
        assertTrue(longAuth.verifyCapturedWebCookies(PlatformType.IQIYI, mapOf("P00001" to "real_iqiyi_auth_token_1234")).isSuccess)
        assertTrue(longAuth.verifyCapturedWebCookies(PlatformType.YOUKU, mapOf("P_pck_rm" to "real_youku_cookie")).isSuccess)
        assertTrue(longAuth.verifyCapturedWebCookies(PlatformType.TENCENT_VIDEO, mapOf("vqq_vusession" to "real_vqq_session")).isSuccess)
    }

    @Test
    fun parsedockPlatformsRouteExtractAndClassifyErrors() {
        val routeCases = mapOf(
            "https://mp.weixin.qq.com/s/abcdef123456" to PlatformType.WECHAT_MP,
            "https://www.acfun.cn/v/ac49028500" to PlatformType.ACFUN,
            "https://x.com/SpaceX/status/1845442658397049011" to PlatformType.X_TWITTER,
            "https://www.tiktok.com/@tiktok/video/7106594312292453675" to PlatformType.TIKTOK,
            "https://youtu.be/dQw4w9WgXcQ" to PlatformType.YOUTUBE,
            "https://www.reddit.com/r/aww/comments/abc123/demo/" to PlatformType.REDDIT,
            "https://vimeo.com/76979871" to PlatformType.VIMEO,
            "https://dai.ly/x84sh87" to PlatformType.DAILYMOTION,
            "https://fb.watch/abc123/" to PlatformType.FACEBOOK,
            "https://www.threads.net/@zuck/post/abc" to PlatformType.THREADS,
            "https://www.pinterest.com/pin/123456789/" to PlatformType.PINTEREST,
            "https://vk.com/video-123_456" to PlatformType.VK,
            "https://ok.ru/video/123456" to PlatformType.OK_RU
        )
        routeCases.forEach { (url, expected) ->
            assertEquals(expected, LinkRouter.route(url)?.platform)
        }

        val http = HttpClientFactory.create()

        // 1. WeChat Official Account article (video + gallery + voice)
        val wxHtml = """
            <html><script>
            var msg_title = '公众号测试文章';
            var nickname = '极客团队';
            var msg_cdn_url = 'https://mmbiz.qpic.cn/cover.jpg';
            var __mpVideoTransInfo = [{"url":"https://mpvideo.qpic.cn/test.mp4","width":1280,"height":720,"format_id":"hd"}];
            </script><body>
            <img data-src="https://mmbiz.qpic.cn/img1.jpg" />
            <mpvoice voice_encode_fileid="MzAwMDA="></mpvoice>
            </body></html>
        """.trimIndent()
        val wxMedia = WeChatMpExtractor(http).parseArticleHtml("wx_1", wxHtml)
        assertEquals("公众号测试文章", wxMedia.title)
        assertEquals("极客团队", wxMedia.author)
        assertEquals(1, wxMedia.streams.size)
        assertEquals(StreamDeliveryKind.DIRECT_MP4, wxMedia.streams.first().effectiveDeliveryKind)
        assertEquals(1, wxMedia.imageUrls.size)
        assertTrue(wxMedia.hasAudioOnly)

        // 2. AcFun ksPlayJson
        val acHtml = """
            <html><script>window.videoInfo={"title":"A站测试","user":{"name":"UpA"},"coverUrl":"https://cdn.acfun.cn/c.jpg","currentVideoInfo":{"ksPlayJson":"{\"adaptationSet\":[{\"representation\":[{\"qualityLabel\":\"1080P60\",\"width\":1920,\"height\":1080,\"codecs\":\"avc1\",\"url\":\"https://tx.acfun.cn/1080.m3u8\"}]}]}"}};</script></html>
        """.trimIndent()
        val acMedia = AcFunExtractor(http).parseFromHtml("ac49028500", acHtml)
        assertEquals("A站测试", acMedia.title)
        assertEquals(StreamDeliveryKind.HLS_STREAM, acMedia.streams.first().effectiveDeliveryKind)
        assertEquals(1080, acMedia.streams.first().height)

        // 3. X (Twitter) FxTwitter JSON
        val fxJson = """
            {"code":200,"tweet":{"text":"Catch https://t.co/abc","author":{"name":"SpaceX","screen_name":"SpaceX"},"media":{"videos":[{"width":1920,"height":1080,"thumbnail_url":"https://pbs.twimg.com/thumb.jpg","variants":[{"url":"https://video.twimg.com/vid/1920x1080/hi.mp4","bitrate":10000000,"content_type":"video/mp4"},{"url":"https://video.twimg.com/pl/p.m3u8","bitrate":0,"content_type":"application/x-mpegURL"}]}],"photos":[{"url":"https://pbs.twimg.com/media/pic.jpg"}]}}}
        """.trimIndent()
        val xMedia = XTwitterExtractor(http).parseFxTwitterJson("1845", fxJson)
        assertEquals("Catch", xMedia.title)
        assertEquals(2, xMedia.streams.size)
        assertEquals(1, xMedia.imageUrls.size)

        // 4. YouTube PlayerResponse
        val ytJson = """
            {"playabilityStatus":{"status":"OK"},"videoDetails":{"title":"YT Demo","author":"Channel","thumbnail":{"thumbnails":[{"url":"https://i.ytimg.com/max.jpg"}]}},"streamingData":{"formats":[{"mimeType":"video/mp4","width":640,"height":360,"qualityLabel":"360p","url":"https://rr1.googlevideo.com/360.mp4"}],"adaptiveFormats":[{"mimeType":"video/mp4; codecs=\"avc1.640028\"","width":1920,"height":1080,"qualityLabel":"1080p","bitrate":2000000,"url":"https://rr1.googlevideo.com/1080.mp4"},{"mimeType":"audio/mp4; codecs=\"mp4a.40.2\"","bitrate":128000,"url":"https://rr1.googlevideo.com/audio.m4a"}]}}
        """.trimIndent()
        val ytMedia = YouTubeExtractor(http).parsePlayerResponse("dQw4w9WgXcQ", ytJson)
        assertEquals("YT Demo", ytMedia.title)
        assertEquals(2, ytMedia.streams.size)
        assertEquals(StreamDeliveryKind.DASH_MUX, ytMedia.streams.first().effectiveDeliveryKind)
        assertEquals(StreamDeliveryKind.DIRECT_MP4, ytMedia.streams.last().effectiveDeliveryKind)
        assertTrue(ytMedia.hasAudioOnly)

        // 5. TikTok + Dailymotion + Error Taxonomy
        val tkHtml = """
            <html><script id="__UNIVERSAL_DATA_FOR_REHYDRATION__">{"__DEFAULT_SCOPE__":{"webapp.video-detail":{"itemInfo":{"itemStruct":{"id":"999","desc":"TK Demo","author":{"nickname":"Creator"},"video":{"width":720,"height":1280,"cover":"https://p16.tiktokcdn.com/c.jpg","playAddr":"https://v16.tiktokcdn.com/play.mp4"}}}}}}</script></html>
        """.trimIndent()
        val tkMedia = TikTokExtractor(http).parseFromHtml("999", tkHtml)
        assertEquals("TK Demo", tkMedia.title)
        assertEquals(1280, tkMedia.streams.first().height)

        val dmJson = """
            {"title":"DM Demo","owner":{"screenname":"Owner"},"poster_url":"https://s2.dmcdn.net/p.jpg","qualities":{"720":[{"type":"video/mp4","url":"https://vod.dmcdn.net/720.mp4"}]}}
        """.trimIndent()
        val dmMedia = GlobalSocialExtractor(http, PlatformType.DAILYMOTION).parseDailymotionMetadata("x84", "https://www.dailymotion.com/video/x84", dmJson)
        assertEquals("DM Demo", dmMedia.title)
        assertEquals(720, dmMedia.streams.first().height)

        val vipErr = classifyParseFailure(PlatformType.IQIYI, "暂未嗅探到流（可能为 VIP 会员或 DRM 保护）")
        assertEquals(ParseFailureCategory.VIP_OR_DRM, vipErr.category)
        assertTrue(vipErr.canTryAuth)
        val regionErr = classifyParseFailure(PlatformType.YOUTUBE, "Read timed out")
        assertEquals(ParseFailureCategory.NETWORK_OR_REGION, regionErr.category)
        assertFalse(regionErr.canTryAuth)

        assertEquals("1.0.0", AppBrand.VERSION_NAME)
        assertEquals(1, AppBrand.VERSION_CODE)
        assertEquals("v1.0.0", AppBrand.VERSION_TAG)
        assertEquals("澄影 · ClearClip", AppBrand.DISPLAY_NAME)
        assertEquals("https://github.com/BeiChen-CN/ClearClip", AppBrand.GITHUB_URL)

        assertTrue(GitHubUpdateChecker.isNewerVersion("v1.0.1", "1.0.0"))
        assertTrue(GitHubUpdateChecker.isNewerVersion("v1.1.0", "1.0.0"))
        assertFalse(GitHubUpdateChecker.isNewerVersion("v1.0.0", "1.0.0"))
        assertFalse(GitHubUpdateChecker.isNewerVersion("v0.9.9", "1.0.0"))
        val parsedRelease = GitHubUpdateChecker.parseReleaseJson(
            """{"tag_name":"v1.2.0","name":"ClearClip v1.2.0","body":"Fix","html_url":"https://github.com/BeiChen-CN/ClearClip/releases/tag/v1.2.0","published_at":"2026-11-30T12:00:00Z","assets":[{"name":"ClearClip-v1.2.0.apk","browser_download_url":"https://github.com/BeiChen-CN/ClearClip/releases/download/v1.2.0/ClearClip-v1.2.0.apk"}]}"""
        )
        assertNotNull(parsedRelease)
        assertEquals("v1.2.0", parsedRelease.tagName)
        assertEquals(
            "https://github.com/BeiChen-CN/ClearClip/releases/download/v1.2.0/ClearClip-v1.2.0.apk",
            parsedRelease.apkDownloadUrl
        )
        assertEquals(
            "v1.0.0",
            GitHubUpdateChecker.parseWebReleaseTag("https://github.com/BeiChen-CN/ClearClip/releases/tag/v1.0.0", "")
        )
    }
}
