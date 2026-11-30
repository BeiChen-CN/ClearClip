package com.mediagrab.auth

import com.mediagrab.model.PlatformSession
import com.mediagrab.model.PlatformType
import com.mediagrab.network.HttpClientFactory
import io.ktor.client.HttpClient
import io.ktor.client.request.forms.submitForm
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.parameters
import kotlinx.serialization.Serializable

data class KuaishouQrChallenge(
    val qrLoginToken: String,
    val qrLoginSignature: String,
    val imageDataBase64: String,
    val sid: String
)

@Serializable
private data class KsQrStartResp(
    val result: Int = -1,
    val qrLoginToken: String? = null,
    val qrLoginSignature: String? = null,
    val imageData: String? = null,
    val error_msg: String? = null
)

@Serializable
private data class KsQrPollResp(
    val result: Int = -1,
    val qrToken: String? = null,
    val error_msg: String? = null
)

@Serializable
private data class KsQrCallbackResp(
    val result: Int = -1,
    @Suppress("PropertyName") val userInfo: KsUserInfo? = null,
    val error_msg: String? = null
)

@Serializable
private data class KsSmsResp(
    val result: Int = -1,
    val error_msg: String? = null,
    @Suppress("PropertyName") val userInfo: KsUserInfo? = null
)

@Serializable
private data class KsUserInfo(
    val userId: Long? = null,
    val userName: String? = null
)

class KuaishouAuthClient(private val client: HttpClient) {
    private val userAgent =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
    private val primarySid = "kuaishou.server.web"

    val officialLoginUrl: String = "https://passport.kuaishou.com/pc/account/login/?sid=kuaishou.server.web"
    val requiredLoginCookieKeys: Set<String> = setOf("passToken", "kuaishou.server.web_st", "userId")

    suspend fun generateQrCode(): Result<KuaishouQrChallenge> = runCatching {
        // Kuaishou /ks/qr/start expects application/x-www-form-urlencoded (JSON body triggers "sid不合法")
        val rawText = client.submitForm(
            url = "https://id.kuaishou.com/rest/c/infra/ks/qr/start",
            formParameters = parameters {
                append("sid", primarySid)
            }
        ) {
            header(HttpHeaders.UserAgent, userAgent)
            header(HttpHeaders.Origin, "https://www.kuaishou.com")
            header(HttpHeaders.Referrer, "https://www.kuaishou.com/")
        }.bodyAsText()

        if (!rawText.trimStart().startsWith("{")) {
            error("快手返回非 JSON 响应，请使用下方内嵌官方登录页扫码")
        }
        val resp = HttpClientFactory.sharedJson.decodeFromString<KsQrStartResp>(rawText)
        val token = resp.qrLoginToken
        val sig = resp.qrLoginSignature
        val rawImg = resp.imageData?.let { img ->
            if ("base64," in img) img.substringAfter("base64,") else img
        }
        if (resp.result != 1 || token.isNullOrBlank() || sig.isNullOrBlank() || rawImg.isNullOrBlank()) {
            error(resp.error_msg ?: "获取快手二维码失败 (result=${resp.result})")
        }
        KuaishouQrChallenge(
            qrLoginToken = token,
            qrLoginSignature = sig,
            imageDataBase64 = rawImg,
            sid = primarySid
        )
    }

    suspend fun pollQrStatus(challenge: KuaishouQrChallenge): QrPollStatus = try {
        val scanResp = client.submitForm(
            url = "https://id.kuaishou.com/rest/c/infra/ks/qr/scanResult",
            formParameters = parameters {
                append("qrLoginToken", challenge.qrLoginToken)
                append("qrLoginSignature", challenge.qrLoginSignature)
                append("sid", challenge.sid)
            }
        ) {
            header(HttpHeaders.UserAgent, userAgent)
            header(HttpHeaders.Origin, "https://www.kuaishou.com")
            header(HttpHeaders.Referrer, "https://www.kuaishou.com/")
        }
        val scanText = scanResp.bodyAsText()
        if (!scanText.trimStart().startsWith("{")) {
            return QrPollStatus.Error("快手扫码状态校验需官方页会话，请使用下方内嵌页")
        }
        val body = HttpClientFactory.sharedJson.decodeFromString<KsQrPollResp>(scanText)
        when {
            body.result == 1 && !body.qrToken.isNullOrBlank() -> {
                finalizeLogin(challenge, body.qrToken, scanResp.headers.getAll(HttpHeaders.SetCookie).orEmpty())
            }
            body.result == 707 -> QrPollStatus.Expired
            body.result == 701 -> QrPollStatus.WaitingScan
            body.result == 702 -> QrPollStatus.ScannedWaitingConfirm
            body.result == 1 -> {
                checkAcceptResult(challenge, scanResp.headers.getAll(HttpHeaders.SetCookie).orEmpty())
            }
            else -> QrPollStatus.Error(body.error_msg ?: "快手扫码状态异常 (result=${body.result})")
        }
    } catch (t: Throwable) {
        QrPollStatus.Error(t.message ?: "快手登录请求异常")
    }

    private suspend fun checkAcceptResult(
        challenge: KuaishouQrChallenge,
        initialSetCookies: List<String>
    ): QrPollStatus {
        val acceptResp = client.submitForm(
            url = "https://id.kuaishou.com/rest/c/infra/ks/qr/acceptResult",
            formParameters = parameters {
                append("qrLoginToken", challenge.qrLoginToken)
                append("qrLoginSignature", challenge.qrLoginSignature)
                append("sid", challenge.sid)
            }
        ) {
            header(HttpHeaders.UserAgent, userAgent)
            header(HttpHeaders.Origin, "https://www.kuaishou.com")
            header(HttpHeaders.Referrer, "https://www.kuaishou.com/")
        }
        val acceptText = acceptResp.bodyAsText()
        if (!acceptText.trimStart().startsWith("{")) return QrPollStatus.ScannedWaitingConfirm
        val body = HttpClientFactory.sharedJson.decodeFromString<KsQrPollResp>(acceptText)
        return when {
            body.result == 1 && !body.qrToken.isNullOrBlank() -> {
                val mergedHeaders = initialSetCookies + acceptResp.headers.getAll(HttpHeaders.SetCookie).orEmpty()
                finalizeLogin(challenge, body.qrToken, mergedHeaders)
            }
            body.result == 707 -> QrPollStatus.Expired
            else -> QrPollStatus.ScannedWaitingConfirm
        }
    }

    suspend fun sendSmsCode(phone: String, countryCode: String = "+86"): SmsSendOutcome {
        val cleanPhone = phone.trim()
        if (cleanPhone.length < 6) return SmsSendOutcome.Failed("请输入有效的手机号")

        return try {
            val rawText = client.submitForm(
                url = "https://id.kuaishou.com/pass/kuaishou/sms/requestMobileCode",
                formParameters = parameters {
                    append("countryCode", countryCode)
                    append("phone", cleanPhone)
                    append("sid", primarySid)
                    append("type", "53")
                }
            ) {
                header(HttpHeaders.UserAgent, userAgent)
                header(HttpHeaders.Origin, "https://passport.kuaishou.com")
                header(HttpHeaders.Referrer, "https://passport.kuaishou.com/")
            }.bodyAsText()

            if (!rawText.trimStart().startsWith("{")) {
                return SmsSendOutcome.RequiresInteractiveVerify(
                    message = "快手需在官方验证页完成发送，请在下方直接登录",
                    loginUrl = officialLoginUrl
                )
            }
            val resp = HttpClientFactory.sharedJson.decodeFromString<KsSmsResp>(rawText)
            if (resp.result == 1) {
                SmsSendOutcome.Sent(challengeToken = cleanPhone)
            } else {
                val msg = resp.error_msg.orEmpty()
                SmsSendOutcome.RequiresInteractiveVerify(
                    message = msg.ifBlank { "需要安全验证 (result=${resp.result})，请在下方官方页完成" },
                    loginUrl = officialLoginUrl
                )
            }
        } catch (_: Throwable) {
            SmsSendOutcome.RequiresInteractiveVerify(
                message = "快手短信发送需通过官方验证页",
                loginUrl = officialLoginUrl
            )
        }
    }

    suspend fun loginWithSms(
        phone: String,
        code: String,
        countryCode: String = "+86"
    ): Result<PlatformSession> = runCatching {
        require(phone.isNotBlank() && code.isNotBlank()) { "请填写手机号与验证码" }
        val resp = client.submitForm(
            url = "https://id.kuaishou.com/pass/kuaishou/login/mobileCode",
            formParameters = parameters {
                append("countryCode", countryCode)
                append("phone", phone.trim())
                append("smsCode", code.trim())
                append("sid", primarySid)
            }
        ) {
            header(HttpHeaders.UserAgent, userAgent)
            header(HttpHeaders.Referrer, "https://passport.kuaishou.com/")
        }
        val rawText = resp.bodyAsText()
        require(rawText.trimStart().startsWith("{")) { "请通过下方内嵌官方登录页完成验证" }
        val body = HttpClientFactory.sharedJson.decodeFromString<KsSmsResp>(rawText)
        if (body.result != 1) {
            error(body.error_msg ?: "快手短信登录失败 (result=${body.result})")
        }
        val cookies = CookieUtils.parseSetCookieHeaders(
            resp.headers.getAll(HttpHeaders.SetCookie).orEmpty()
        )
        require(cookies.isNotEmpty()) { "快手未返回有效 Cookie" }
        PlatformSession(
            platform = PlatformType.KUAISHOU,
            cookies = cookies,
            accountName = body.userInfo?.userName ?: cookies["userId"]?.let { "快手用户($it)" } ?: "快手账号",
            accountId = body.userInfo?.userId?.toString() ?: cookies["userId"],
            isValid = true
        )
    }

    fun buildSessionFromCookies(cookies: Map<String, String>): Result<PlatformSession> = runCatching {
        require(cookies.keys.any { it in requiredLoginCookieKeys }) {
            "未检测到快手登录凭证"
        }
        PlatformSession(
            platform = PlatformType.KUAISHOU,
            cookies = cookies,
            accountName = cookies["userId"]?.let { "快手用户($it)" } ?: "快手账号",
            accountId = cookies["userId"],
            isValid = true
        )
    }

    private suspend fun finalizeLogin(
        challenge: KuaishouQrChallenge,
        qrToken: String,
        initialSetCookies: List<String>
    ): QrPollStatus {
        val cookies = linkedMapOf<String, String>()
        cookies.putAll(CookieUtils.parseSetCookieHeaders(initialSetCookies))

        val callbackHttp = client.submitForm(
            url = "https://id.kuaishou.com/rest/c/infra/ks/qr/callback",
            formParameters = parameters {
                append("qrToken", qrToken)
                append("sid", challenge.sid)
            }
        ) {
            header(HttpHeaders.UserAgent, userAgent)
            header(HttpHeaders.Origin, "https://www.kuaishou.com")
            header(HttpHeaders.Referrer, "https://www.kuaishou.com/")
        }
        cookies.putAll(
            CookieUtils.parseSetCookieHeaders(
                callbackHttp.headers.getAll(HttpHeaders.SetCookie).orEmpty()
            )
        )
        val callbackText = callbackHttp.bodyAsText()
        val callbackBody = if (callbackText.trimStart().startsWith("{")) {
            runCatching { HttpClientFactory.sharedJson.decodeFromString<KsQrCallbackResp>(callbackText) }.getOrNull()
        } else null

        if ((callbackBody == null || callbackBody.result != 1) && cookies.isEmpty()) {
            return QrPollStatus.Error(callbackBody?.error_msg ?: "快手换取 Cookie 失败，请使用下方内嵌官方登录页")
        }
        return QrPollStatus.Success(
            PlatformSession(
                platform = PlatformType.KUAISHOU,
                cookies = cookies,
                accountName = callbackBody?.userInfo?.userName ?: "快手账号",
                accountId = callbackBody?.userInfo?.userId?.toString(),
                isValid = cookies.isNotEmpty()
            )
        )
    }

    fun importManualCookie(rawCookie: String): Result<PlatformSession> = runCatching {
        val cookies = CookieUtils.parseCookieHeader(rawCookie)
        require(cookies.isNotEmpty()) { "请输入有效的快手 Cookie" }
        PlatformSession(
            platform = PlatformType.KUAISHOU,
            cookies = cookies,
            accountName = cookies["userId"]?.let { "快手用户($it)" } ?: "快手账号",
            accountId = cookies["userId"],
            isValid = true
        )
    }
}
