package com.mediagrab.auth

import com.mediagrab.model.PlatformSession
import com.mediagrab.model.PlatformType
import com.mediagrab.network.HttpClientFactory
import io.ktor.client.HttpClient
import io.ktor.client.request.forms.submitForm
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsBytes
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.Parameters
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.random.Random

data class IqiyiQrChallenge(
    val token: String,
    val qrUrl: String
)

data class YoukuQrChallenge(
    val lgToken: String,
    val imageBytes: ByteArray,
    val initialCookies: Map<String, String> = emptyMap()
)

data class TencentQrChallenge(
    val qrsig: String,
    val imageBytes: ByteArray
)

data class HongguoQrChallenge(
    val token: String,
    val qrUrl: String
)

/**
 * Direct QR authentication + strict web-session verification for long-video & drama platforms
 * (iQIYI, Youku, Tencent Video, Hongguo), rejecting anonymous visitor cookies.
 */
class LongVideoAuthClient(private val client: HttpClient) {
    private val json = HttpClientFactory.sharedJson
    private val desktopUa =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

    // region iQIYI
    suspend fun generateIqiyiQrCode(): Result<IqiyiQrChallenge> = runCatching {
        val resp = client.submitForm(
            url = "https://passport.iqiyi.com/apis/qrcode/gen_login_token.action",
            formParameters = Parameters.build {
                append("agenttype", "1")
                append("ptid", "01010021010000000000")
                append("formSDK", "1")
                append("sdk_version", "1.0.0")
                append("surl", "1")
                append("device_name", com.mediagrab.ui.AppBrand.NAME_EN)
            }
        ) {
            header(HttpHeaders.UserAgent, desktopUa)
            header(HttpHeaders.Referrer, "https://www.iqiyi.com/")
            header(HttpHeaders.Origin, "https://passport.iqiyi.com")
        }
        val root = json.parseToJsonElement(resp.bodyAsText()).jsonObject
        val code = root["code"]?.jsonPrimitive?.contentOrNull.orEmpty()
        require(code == "A00000") { root["msg"]?.jsonPrimitive?.contentOrNull ?: "爱奇艺二维码接口异常 ($code)" }
        val data = root["data"]?.jsonObject ?: error("爱奇艺二维码返回缺少 data")
        val token = data["token"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val url = data["url"]?.jsonPrimitive?.contentOrNull
            ?: data["qrcode"]?.jsonPrimitive?.contentOrNull
            ?: "https://passport.iqiyi.com/pages/login/qr.html?token=$token"
        require(token.isNotBlank() && url.startsWith("http")) { "爱奇艺二维码生成失败" }
        IqiyiQrChallenge(token = token, qrUrl = url)
    }

    suspend fun pollIqiyiQrStatus(challenge: IqiyiQrChallenge): QrPollStatus = runCatching {
        val resp = client.submitForm(
            url = "https://passport.iqiyi.com/apis/qrcode/is_token_login.action",
            formParameters = Parameters.build {
                append("agenttype", "1")
                append("ptid", "01010021010000000000")
                append("formSDK", "1")
                append("sdk_version", "1.0.0")
                append("token", challenge.token)
            }
        ) {
            header(HttpHeaders.UserAgent, desktopUa)
            header(HttpHeaders.Referrer, "https://www.iqiyi.com/")
        }
        val setCookies = CookieUtils.parseSetCookieHeaders(resp.headers.getAll(HttpHeaders.SetCookie).orEmpty())
        val root = json.parseToJsonElement(resp.bodyAsText()).jsonObject
        val code = root["code"]?.jsonPrimitive?.contentOrNull.orEmpty()
        when (code) {
            "A00001" -> QrPollStatus.WaitingScan
            "P00503" -> QrPollStatus.ScannedWaitingConfirm
            "P00501", "P00502" -> QrPollStatus.Expired
            "A00000" -> {
                val data = root["data"] as? JsonObject
                val authCookie = data?.get("authcookie")?.jsonPrimitive?.contentOrNull ?: setCookies["P00001"]
                val uid = data?.get("uid")?.jsonPrimitive?.contentOrNull ?: setCookies["P00003"]
                val nickname = data?.get("nickname")?.jsonPrimitive?.contentOrNull
                    ?: data?.get("userinfo")?.jsonObject?.get("nickname")?.jsonPrimitive?.contentOrNull
                    ?: "爱奇艺用户"
                val merged = buildMap {
                    putAll(setCookies)
                    if (!authCookie.isNullOrBlank()) put("P00001", authCookie)
                    if (!uid.isNullOrBlank()) put("P00003", uid)
                }
                if (merged["P00001"].isNullOrBlank()) {
                    QrPollStatus.ScannedWaitingConfirm
                } else {
                    QrPollStatus.Success(
                        PlatformSession(
                            platform = PlatformType.IQIYI,
                            cookies = merged,
                            accountId = uid,
                            accountName = nickname
                        )
                    )
                }
            }
            else -> QrPollStatus.WaitingScan
        }
    }.getOrElse { QrPollStatus.Error(it.message ?: "爱奇艺扫码轮询失败") }
    // endregion

    // region Youku (Alibaba / Taobao SSO)
    suspend fun generateYoukuQrCode(): Result<YoukuQrChallenge> = runCatching {
        val resp = client.get(
            "https://qrlogin.taobao.com/qrcodelogin/generateQRCode4Login.do?from=tbTop"
        ) {
            header(HttpHeaders.UserAgent, desktopUa)
            header(HttpHeaders.Referrer, "https://www.youku.com/")
        }
        val initCookies = CookieUtils.parseSetCookieHeaders(resp.headers.getAll(HttpHeaders.SetCookie).orEmpty())
        val text = resp.bodyAsText().trim()
        require(text.isNotBlank()) { "优酷二维码接口响应为空" }
        val jsonText = stripJsonp(text)
        val root = json.parseToJsonElement(jsonText).jsonObject
        val lgToken = root["lgToken"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val rawUrl = root["url"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val imgUrl = when {
            rawUrl.startsWith("//") -> "https:$rawUrl"
            rawUrl.startsWith("http") -> rawUrl
            else -> ""
        }
        require(lgToken.isNotBlank() && imgUrl.isNotBlank()) { "优酷/淘宝统一登录二维码获取失败" }
        val imgBytes = client.get(imgUrl) {
            header(HttpHeaders.UserAgent, desktopUa)
            header(HttpHeaders.Referrer, "https://login.taobao.com/")
        }.bodyAsBytes()
        require(imgBytes.size > 100) { "优酷二维码图片下载失败" }
        YoukuQrChallenge(lgToken = lgToken, imageBytes = imgBytes, initialCookies = initCookies)
    }

    suspend fun pollYoukuQrStatus(challenge: YoukuQrChallenge): QrPollStatus = runCatching {
        val resp = client.get(
            "https://qrlogin.taobao.com/qrcodelogin/qrcodeLoginCheck.do?lgToken=${challenge.lgToken}&defaulturl=https%3A%2F%2Fwww.youku.com"
        ) {
            header(HttpHeaders.UserAgent, desktopUa)
            header(HttpHeaders.Referrer, "https://www.youku.com/")
            if (challenge.initialCookies.isNotEmpty()) {
                header(HttpHeaders.Cookie, challenge.initialCookies.entries.joinToString("; ") { (k, v) -> "$k=$v" })
            }
        }
        val cookies = challenge.initialCookies.toMutableMap()
        cookies.putAll(CookieUtils.parseSetCookieHeaders(resp.headers.getAll(HttpHeaders.SetCookie).orEmpty()))
        val rawText = resp.bodyAsText().trim()
        if (rawText.isBlank()) return@runCatching QrPollStatus.WaitingScan
        val root = json.parseToJsonElement(stripJsonp(rawText)).jsonObject
        val code = root["code"]?.jsonPrimitive?.contentOrNull.orEmpty()
        when (code) {
            "10000" -> QrPollStatus.WaitingScan
            "10001" -> QrPollStatus.ScannedWaitingConfirm
            "10004", "10005" -> QrPollStatus.Expired
            "10006" -> {
                val redirectUrl = root["url"]?.jsonPrimitive?.contentOrNull
                if (!redirectUrl.isNullOrBlank() && redirectUrl.startsWith("http")) {
                    runCatching {
                        val redirectResp = client.get(redirectUrl) {
                            header(HttpHeaders.UserAgent, desktopUa)
                        }
                        cookies.putAll(
                            CookieUtils.parseSetCookieHeaders(
                                redirectResp.headers.getAll(HttpHeaders.SetCookie).orEmpty()
                            )
                        )
                    }
                }
                if (cookies["P_pck_rm"].isNullOrBlank() && cookies["_nk_"].isNullOrBlank() && cookies["cookie2"].isNullOrBlank()) {
                    QrPollStatus.Error("扫码确认后未获得优酷有效会话，请改用安全登录窗")
                } else {
                    QrPollStatus.Success(
                        PlatformSession(
                            platform = PlatformType.YOUKU,
                            cookies = cookies,
                            accountId = cookies["_nk_"] ?: cookies["P_pck_rm"],
                            accountName = cookies["_nk_"] ?: "优酷已登录"
                        )
                    )
                }
            }
            else -> QrPollStatus.WaitingScan
        }
    }.getOrElse { QrPollStatus.Error(it.message ?: "优酷扫码轮询失败") }
    // endregion

    // region Tencent Video (QQ ptlogin2)
    suspend fun generateTencentQrCode(): Result<TencentQrChallenge> = runCatching {
        val randT = "0.${Random.nextInt(100000, 999999)}"
        val resp = client.get(
            "https://ssl.ptlogin2.qq.com/ptqrshow?appid=549000912&e=2&l=M&s=3&d=72&v=4&t=$randT&daid=5&pt_3rd_aid=0"
        ) {
            header(HttpHeaders.UserAgent, desktopUa)
            header(HttpHeaders.Referrer, "https://v.qq.com/")
        }
        val cookies = CookieUtils.parseSetCookieHeaders(resp.headers.getAll(HttpHeaders.SetCookie).orEmpty())
        val qrsig = cookies["qrsig"].orEmpty()
        val bytes = resp.bodyAsBytes()
        require(qrsig.isNotBlank() && bytes.size > 100) { "腾讯 QQ 登录二维码获取失败" }
        TencentQrChallenge(qrsig = qrsig, imageBytes = bytes)
    }

    suspend fun pollTencentQrStatus(challenge: TencentQrChallenge): QrPollStatus = runCatching {
        val ptqrtoken = hash33(challenge.qrsig)
        val resp = client.get(
            "https://ssl.ptlogin2.qq.com/ptqrlogin?u1=https%3A%2F%2Fv.qq.com%2F&ptqrtoken=$ptqrtoken&ptredirect=1&h=1&t=1&g=1&from_ui=1&ptlang=2052&action=0-0-1700000000000&js_ver=24030410&js_type=1&login_sig=&pt_uistyle=40&aid=549000912&daid=5&"
        ) {
            header(HttpHeaders.UserAgent, desktopUa)
            header(HttpHeaders.Referrer, "https://xui.ptlogin2.qq.com/")
            header(HttpHeaders.Cookie, "qrsig=${challenge.qrsig}")
        }
        val cookies = CookieUtils.parseSetCookieHeaders(resp.headers.getAll(HttpHeaders.SetCookie).orEmpty()).toMutableMap()
        val body = resp.bodyAsText()
        val args = Regex("""'([^']*)'""").findAll(body).map { it.groupValues[1] }.toList()
        val statusCode = args.getOrNull(0).orEmpty()
        when (statusCode) {
            "66" -> QrPollStatus.WaitingScan
            "67" -> QrPollStatus.ScannedWaitingConfirm
            "65" -> QrPollStatus.Expired
            "0" -> {
                val checkSigUrl = args.getOrNull(2).orEmpty()
                val nickname = args.getOrNull(5)?.takeIf { it.isNotBlank() } ?: "腾讯视频用户"
                if (checkSigUrl.startsWith("http")) {
                    runCatching {
                        val sigResp = client.get(checkSigUrl) {
                            header(HttpHeaders.UserAgent, desktopUa)
                            if (cookies.isNotEmpty()) {
                                header(HttpHeaders.Cookie, cookies.entries.joinToString("; ") { (k, v) -> "$k=$v" })
                            }
                        }
                        cookies.putAll(
                            CookieUtils.parseSetCookieHeaders(
                                sigResp.headers.getAll(HttpHeaders.SetCookie).orEmpty()
                            )
                        )
                    }
                }
                if (cookies["skey"].isNullOrBlank() && cookies["p_skey"].isNullOrBlank() && cookies["vqq_vusession"].isNullOrBlank()) {
                    QrPollStatus.Error("未提取到腾讯有效凭证，请通过安全登录窗完成授权")
                } else {
                    QrPollStatus.Success(
                        PlatformSession(
                            platform = PlatformType.TENCENT_VIDEO,
                            cookies = cookies,
                            accountId = cookies["uin"],
                            accountName = nickname
                        )
                    )
                }
            }
            else -> QrPollStatus.Error(args.getOrNull(4)?.takeIf { it.isNotBlank() } ?: "腾讯视频扫码异常 ($statusCode)")
        }
    }.getOrElse { QrPollStatus.Error(it.message ?: "腾讯视频扫码轮询失败") }

    private fun hash33(qrsig: String): Long {
        var e = 0L
        for (ch in qrsig) {
            e += (e shl 5) + ch.code.toLong()
        }
        return e and 0x7FFFFFFFL
    }
    // endregion

    // region Hongguo Short Drama (Bytedance SSO QR + anti-guest guard)
    suspend fun generateHongguoQrCode(): Result<HongguoQrChallenge> = runCatching {
        val resp = client.get(
            "https://sso.douyin.com/get_qrcode/?service=https%3A%2F%2Fwww.novelquickapp.com%2F&need_logo=false&aid=6383&account_sdk_source=sso"
        ) {
            header(HttpHeaders.UserAgent, desktopUa)
            header(HttpHeaders.Referrer, "https://www.novelquickapp.com/")
        }
        val root = json.parseToJsonElement(resp.bodyAsText()).jsonObject
        val data = root["data"]?.jsonObject ?: error("红果/字节 SSO 二维码需网页风控签名")
        val token = data["token"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val url = data["qrcode_index_url"]?.jsonPrimitive?.contentOrNull.orEmpty()
        require(token.isNotBlank() && url.isNotBlank()) { "请通过安全登录窗登录红果账号" }
        HongguoQrChallenge(token = token, qrUrl = url)
    }

    suspend fun pollHongguoQrStatus(challenge: HongguoQrChallenge): QrPollStatus = runCatching {
        val resp = client.get(
            "https://sso.douyin.com/check_qrconnect/?token=${challenge.token}&service=https%3A%2F%2Fwww.novelquickapp.com%2F&aid=6383&account_sdk_source=sso"
        ) {
            header(HttpHeaders.UserAgent, desktopUa)
        }
        val cookies = CookieUtils.parseSetCookieHeaders(resp.headers.getAll(HttpHeaders.SetCookie).orEmpty())
        val root = json.parseToJsonElement(resp.bodyAsText()).jsonObject
        val data = root["data"]?.jsonObject ?: return@runCatching QrPollStatus.WaitingScan
        val status = data["status"]?.jsonPrimitive?.contentOrNull.orEmpty()
        when (status) {
            "1", "new" -> QrPollStatus.WaitingScan
            "2", "scanned" -> QrPollStatus.ScannedWaitingConfirm
            "5", "expired" -> QrPollStatus.Expired
            "3", "confirmed" -> {
                val hasRealAuth = !cookies["sessionid"].isNullOrBlank() ||
                    !cookies["sessionid_ss"].isNullOrBlank() ||
                    !cookies["sid_tt"].isNullOrBlank()
                if (!hasRealAuth) {
                    QrPollStatus.Error("扫码确认后未获得有效登录态，请通过安全登录窗完成验证")
                } else {
                    QrPollStatus.Success(
                        PlatformSession(
                            platform = PlatformType.HONGGUO,
                            cookies = cookies,
                            accountId = cookies["uid_tt"],
                            accountName = "红果用户"
                        )
                    )
                }
            }
            else -> QrPollStatus.WaitingScan
        }
    }.getOrElse { QrPollStatus.Error(it.message ?: "红果扫码轮询失败") }
    // endregion

    /**
     * Strictly verifies cookies captured from WebView or manual import for the 4 platforms,
     * rejecting anonymous visitor cookies such as `ttwid`, `cna`, or bare `main_login`.
     */
    fun verifyCapturedWebCookies(
        platform: PlatformType,
        cookies: Map<String, String>
    ): Result<PlatformSession> = runCatching {
        require(cookies.isNotEmpty()) { "未检测到任何 Cookie，请先完成登录" }
        val hasValidAuth = when (platform) {
            PlatformType.IQIYI -> !cookies["P00001"].isNullOrBlank()
            PlatformType.YOUKU -> !cookies["P_pck_rm"].isNullOrBlank() || !cookies["_nk_"].isNullOrBlank() || !cookies["cookie2"].isNullOrBlank()
            PlatformType.TENCENT_VIDEO -> !cookies["vqq_vusession"].isNullOrBlank() || !cookies["p_skey"].isNullOrBlank() || !cookies["skey"].isNullOrBlank()
            PlatformType.HONGGUO -> !cookies["sessionid"].isNullOrBlank() || !cookies["sessionid_ss"].isNullOrBlank() || !cookies["sid_tt"].isNullOrBlank()
            else -> false
        }
        require(hasValidAuth) {
            "仅检测到 ${platform.displayName} 访客凭证，尚未完成真实账号登录（请扫码或完成账号验证）"
        }
        val uid = cookies["P00003"]
            ?: cookies["uid_tt"]
            ?: cookies["uin"]
            ?: cookies["_nk_"]
            ?: cookies["vqq_openid"]
            ?: "user"
        PlatformSession(
            platform = platform,
            cookies = cookies,
            accountId = uid,
            accountName = "${platform.shortTag} 已登录"
        )
    }

    private fun stripJsonp(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.startsWith("{")) return trimmed
        val first = trimmed.indexOf('{')
        val last = trimmed.lastIndexOf('}')
        return if (first >= 0 && last > first) trimmed.substring(first, last + 1) else trimmed
    }
}
