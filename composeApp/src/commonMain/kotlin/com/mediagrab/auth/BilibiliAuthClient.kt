package com.mediagrab.auth

import com.mediagrab.model.PlatformSession
import com.mediagrab.model.PlatformType
import io.ktor.client.HttpClient
import io.ktor.client.request.forms.submitForm
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import com.mediagrab.network.HttpClientFactory
import io.ktor.http.parameters
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

sealed interface QrPollStatus {
    data object WaitingScan : QrPollStatus
    data object ScannedWaitingConfirm : QrPollStatus
    data object Expired : QrPollStatus
    data class Success(val session: PlatformSession) : QrPollStatus
    data class Error(val message: String) : QrPollStatus
}

sealed interface SmsSendOutcome {
    data class Sent(
        val challengeToken: String,
        val message: String = "验证码已发送"
    ) : SmsSendOutcome

    data class RequiresInteractiveVerify(
        val message: String,
        val loginUrl: String
    ) : SmsSendOutcome

    data class Failed(val message: String) : SmsSendOutcome
}

data class BilibiliQrChallenge(
    val qrUrl: String,
    val qrcodeKey: String
)

@Serializable
private data class BiliGenerateResp(
    val code: Int = -1,
    val message: String = "",
    val data: BiliGenerateData? = null
)

@Serializable
private data class BiliGenerateData(
    val url: String = "",
    @SerialName("qrcode_key") val qrcodeKey: String = ""
)

@Serializable
private data class BiliPollResp(
    val code: Int = -1,
    val message: String = "",
    val data: BiliPollData? = null
)

@Serializable
private data class BiliPollData(
    val url: String = "",
    @SerialName("refresh_token") val refreshToken: String = "",
    val timestamp: Long = 0L,
    val code: Int = -1,
    val message: String = ""
)

@Serializable
private data class BiliNavResp(
    val code: Int = -1,
    val data: BiliNavData? = null
)

@Serializable
private data class BiliNavData(
    val isLogin: Boolean = false,
    val uname: String? = null,
    val mid: Long? = null
)

@Serializable
private data class BiliCaptchaResp(
    val code: Int = -1,
    val message: String = "",
    val data: BiliCaptchaData? = null
)

@Serializable
private data class BiliCaptchaData(
    val type: String = "",
    val token: String = "",
    val geetest: BiliGeetestData? = null
)

@Serializable
private data class BiliGeetestData(
    val challenge: String = "",
    val gt: String = ""
)

@Serializable
private data class BiliSmsSendResp(
    val code: Int = -1,
    val message: String = "",
    val data: BiliSmsSendData? = null
)

@Serializable
private data class BiliSmsSendData(
    @SerialName("captcha_key") val captchaKey: String = ""
)

@Serializable
private data class BiliSmsLoginResp(
    val code: Int = -1,
    val message: String = "",
    val data: BiliSmsLoginData? = null
)

@Serializable
private data class BiliSmsLoginData(
    val url: String = "",
    @SerialName("refresh_token") val refreshToken: String = ""
)

class BilibiliAuthClient(private val client: HttpClient) {
    private val userAgent =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

    val officialLoginUrl: String = "https://passport.bilibili.com/h5-app/passport/login"
    val requiredLoginCookieKeys: Set<String> = setOf("SESSDATA")

    suspend fun generateQrCode(): Result<BilibiliQrChallenge> = runCatching {
        val raw = client.get(
            "https://passport.bilibili.com/x/passport-login/web/qrcode/generate"
        ) {
            header(HttpHeaders.UserAgent, userAgent)
            header(HttpHeaders.Referrer, officialLoginUrl)
        }.bodyAsText()
        require(raw.trimStart().startsWith("{")) { "B站返回非 JSON 响应" }
        val resp = HttpClientFactory.sharedJson.decodeFromString<BiliGenerateResp>(raw)

        val data = resp.data ?: error(resp.message.ifBlank { "获取二维码失败 (code=${resp.code})" })
        if (resp.code != 0 || data.url.isBlank() || data.qrcodeKey.isBlank()) {
            error(resp.message.ifBlank { "获取二维码失败 (code=${resp.code})" })
        }
        BilibiliQrChallenge(qrUrl = data.url, qrcodeKey = data.qrcodeKey)
    }

    suspend fun pollQrStatus(qrcodeKey: String): QrPollStatus = try {
        val httpResponse = client.get(
            "https://passport.bilibili.com/x/passport-login/web/qrcode/poll"
        ) {
            parameter("qrcode_key", qrcodeKey)
            header(HttpHeaders.UserAgent, userAgent)
            header(HttpHeaders.Referrer, officialLoginUrl)
        }
        val rawPoll = httpResponse.bodyAsText()
        if (!rawPoll.trimStart().startsWith("{")) return QrPollStatus.Error("B站扫码轮询返回异常")
        val body = HttpClientFactory.sharedJson.decodeFromString<BiliPollResp>(rawPoll)
        val data = body.data ?: return QrPollStatus.Error(body.message.ifBlank { "轮询返回为空" })

        when (data.code) {
            86101 -> QrPollStatus.WaitingScan
            86090 -> QrPollStatus.ScannedWaitingConfirm
            86038 -> QrPollStatus.Expired
            0 -> {
                val cookies = collectAuthCookies(
                    setCookies = httpResponse.headers.getAll(HttpHeaders.SetCookie).orEmpty(),
                    crossUrl = data.url,
                    refreshToken = data.refreshToken
                )
                val cookieHeader = cookies.entries.joinToString("; ") { "${it.key}=${it.value}" }
                val navInfo = fetchNavInfo(cookieHeader)
                QrPollStatus.Success(
                    PlatformSession(
                        platform = PlatformType.BILIBILI,
                        cookies = cookies,
                        accountName = navInfo?.uname,
                        accountId = navInfo?.mid?.toString(),
                        updatedAtEpochMs = data.timestamp.takeIf { it > 0 } ?: 0L,
                        isValid = cookies.containsKey("SESSDATA") || navInfo?.isLogin == true
                    )
                )
            }
            else -> QrPollStatus.Error(data.message.ifBlank { "未知状态码: ${data.code}" })
        }
    } catch (t: Throwable) {
        QrPollStatus.Error(t.message ?: "网络请求异常")
    }

    suspend fun sendSmsCode(phone: String, cid: String = "86"): SmsSendOutcome {
        val cleanPhone = phone.trim()
        if (cleanPhone.length < 6) return SmsSendOutcome.Failed("请输入有效的手机号")

        return try {
            val rawCaptcha = client.get(
                "https://passport.bilibili.com/x/passport-login/web/captcha/combine"
            ) {
                parameter("source", "main_web")
                header(HttpHeaders.UserAgent, userAgent)
                header(HttpHeaders.Referrer, officialLoginUrl)
            }.bodyAsText()
            if (!rawCaptcha.trimStart().startsWith("{")) {
                return SmsSendOutcome.RequiresInteractiveVerify("请使用下方官方页面登录", officialLoginUrl)
            }
            val captchaResp = HttpClientFactory.sharedJson.decodeFromString<BiliCaptchaResp>(rawCaptcha)

            val gt = captchaResp.data?.geetest?.gt.orEmpty()
            val challenge = captchaResp.data?.geetest?.challenge.orEmpty()
            val token = captchaResp.data?.token.orEmpty()

            if (captchaResp.data?.type == "geetest" && gt.isNotBlank() && challenge.isNotBlank()) {
                return SmsSendOutcome.RequiresInteractiveVerify(
                    message = "B站短信登录需完成极验人机验证，请在下方官方登录页直接完成",
                    loginUrl = officialLoginUrl
                )
            }

            val rawSend = client.submitForm(
                url = "https://passport.bilibili.com/x/passport-login/web/sms/send",
                formParameters = parameters {
                    append("cid", cid)
                    append("tel", cleanPhone)
                    append("source", "main_web")
                    if (token.isNotBlank()) append("token", token)
                    if (challenge.isNotBlank()) append("challenge", challenge)
                }
            ) {
                header(HttpHeaders.UserAgent, userAgent)
                header(HttpHeaders.Referrer, officialLoginUrl)
            }.bodyAsText()
            if (!rawSend.trimStart().startsWith("{")) {
                return SmsSendOutcome.RequiresInteractiveVerify("请使用下方官方页面登录", officialLoginUrl)
            }
            val sendResp = HttpClientFactory.sharedJson.decodeFromString<BiliSmsSendResp>(rawSend)

            val captchaKey = sendResp.data?.captchaKey.orEmpty()
            when {
                sendResp.code == 0 && captchaKey.isNotBlank() -> SmsSendOutcome.Sent(captchaKey)
                sendResp.code == -105 || sendResp.code == 2400 -> SmsSendOutcome.RequiresInteractiveVerify(
                    message = "需先通过安全验证，请在下方官方页面完成短信登录",
                    loginUrl = officialLoginUrl
                )
                else -> SmsSendOutcome.Failed(sendResp.message.ifBlank { "发送失败 (code=${sendResp.code})" })
            }
        } catch (t: Throwable) {
            SmsSendOutcome.Failed(t.message ?: "短信发送失败")
        }
    }

    suspend fun loginWithSms(
        phone: String,
        code: String,
        captchaKey: String,
        cid: String = "86"
    ): Result<PlatformSession> = runCatching {
        require(phone.isNotBlank() && code.isNotBlank() && captchaKey.isNotBlank()) {
            "请填写完整的手机号与验证码"
        }
        val resp = client.submitForm(
            url = "https://passport.bilibili.com/x/passport-login/web/sms/login",
            formParameters = parameters {
                append("cid", cid)
                append("tel", phone.trim())
                append("code", code.trim())
                append("source", "main_web")
                append("captcha_key", captchaKey)
            }
        ) {
            header(HttpHeaders.UserAgent, userAgent)
            header(HttpHeaders.Referrer, officialLoginUrl)
        }
        val rawLogin = resp.bodyAsText()
        require(rawLogin.trimStart().startsWith("{")) { "请在官方页面完成短信登录" }
        val body = HttpClientFactory.sharedJson.decodeFromString<BiliSmsLoginResp>(rawLogin)
        if (body.code != 0) {
            error(body.message.ifBlank { "短信登录失败 (code=${body.code})" })
        }
        val cookies = collectAuthCookies(
            setCookies = resp.headers.getAll(HttpHeaders.SetCookie).orEmpty(),
            crossUrl = body.data?.url.orEmpty(),
            refreshToken = body.data?.refreshToken.orEmpty()
        )
        val cookieHeader = cookies.entries.joinToString("; ") { "${it.key}=${it.value}" }
        val navInfo = fetchNavInfo(cookieHeader)
        require(cookies.containsKey("SESSDATA") || navInfo?.isLogin == true) {
            "未能获取有效 B站 Cookie"
        }
        PlatformSession(
            platform = PlatformType.BILIBILI,
            cookies = cookies,
            accountName = navInfo?.uname ?: "B站账号",
            accountId = navInfo?.mid?.toString(),
            isValid = true
        )
    }

    suspend fun verifyCapturedCookies(cookies: Map<String, String>): Result<PlatformSession> = runCatching {
        require(cookies.containsKey("SESSDATA")) { "未检测到 SESSDATA" }
        val normalizedHeader = cookies.entries.joinToString("; ") { "${it.key}=${it.value}" }
        val nav = fetchNavInfo(normalizedHeader)
        PlatformSession(
            platform = PlatformType.BILIBILI,
            cookies = cookies,
            accountName = nav?.uname ?: cookies["DedeUserID"]?.let { "UID:$it" } ?: "B站账号",
            accountId = nav?.mid?.toString() ?: cookies["DedeUserID"],
            isValid = true
        )
    }

    suspend fun verifyCookie(cookieHeader: String): Result<PlatformSession> = runCatching {
        val cookies = CookieUtils.parseCookieHeader(cookieHeader)
        require(cookies.isNotEmpty()) { "Cookie 不能为空" }
        val normalizedHeader = cookies.entries.joinToString("; ") { "${it.key}=${it.value}" }
        val nav = fetchNavInfo(normalizedHeader)
        val valid = nav?.isLogin == true
        require(valid) { "B站 Cookie 无效或已过期" }
        PlatformSession(
            platform = PlatformType.BILIBILI,
            cookies = cookies,
            accountName = nav.uname,
            accountId = nav.mid?.toString(),
            isValid = true
        )
    }

    private suspend fun collectAuthCookies(
        setCookies: List<String>,
        crossUrl: String,
        refreshToken: String
    ): LinkedHashMap<String, String> {
        val cookies = linkedMapOf<String, String>()
        cookies.putAll(CookieUtils.parseSetCookieHeaders(setCookies))
        if (crossUrl.isNotBlank()) {
            extractQueryCookies(crossUrl, cookies)
            runCatching {
                val crossResp = client.get(crossUrl) {
                    header(HttpHeaders.UserAgent, userAgent)
                }
                cookies.putAll(
                    CookieUtils.parseSetCookieHeaders(
                        crossResp.headers.getAll(HttpHeaders.SetCookie).orEmpty()
                    )
                )
            }
        }
        if (refreshToken.isNotBlank()) {
            cookies["ac_time_value"] = refreshToken
        }
        return cookies
    }

    private suspend fun fetchNavInfo(cookieHeader: String): BiliNavData? {
        if (cookieHeader.isBlank()) return null
        return runCatching {
            val raw = client.get("https://api.bilibili.com/x/web-interface/nav") {
                header(HttpHeaders.UserAgent, userAgent)
                header(HttpHeaders.Cookie, cookieHeader)
                header(HttpHeaders.Referrer, "https://www.bilibili.com/")
            }.bodyAsText()
            if (!raw.trimStart().startsWith("{")) return@runCatching null
            HttpClientFactory.sharedJson.decodeFromString<BiliNavResp>(raw).data
        }.getOrNull()
    }

    private fun extractQueryCookies(url: String, target: MutableMap<String, String>) {
        val query = url.substringAfter('?', "")
        if (query.isBlank()) return
        query.split('&').forEach { pair ->
            val idx = pair.indexOf('=')
            if (idx > 0) {
                val key = pair.substring(0, idx)
                val value = pair.substring(idx + 1)
                if (key in setOf("DedeUserID", "DedeUserID__ckMd5", "SESSDATA", "bili_jct", "sid") &&
                    value.isNotBlank()
                ) {
                    target[key] = value
                }
            }
        }
    }
}
