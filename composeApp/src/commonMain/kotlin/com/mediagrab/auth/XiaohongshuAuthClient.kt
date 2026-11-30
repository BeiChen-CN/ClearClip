package com.mediagrab.auth

import com.mediagrab.model.PlatformSession
import com.mediagrab.model.PlatformType
import com.mediagrab.network.HttpClientFactory
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class XiaohongshuQrChallenge(
    val qrId: String,
    val code: String,
    val url: String
)

@Serializable
private data class XhsQrCreateReq(
    @SerialName("qr_type") val qrType: Int = 1
)

@Serializable
private data class XhsQrCreateResp(
    val success: Boolean = false,
    val code: Int = -1,
    val msg: String = "",
    val data: XhsQrCreateData? = null
)

@Serializable
private data class XhsQrCreateData(
    @SerialName("qr_id") val qrId: String = "",
    val code: String = "",
    val url: String = ""
)

@Serializable
private data class XhsQrStatusResp(
    val success: Boolean = false,
    val code: Int = -1,
    val msg: String = "",
    val data: XhsQrStatusData? = null
)

@Serializable
private data class XhsQrStatusData(
    @SerialName("code_status") val codeStatus: Int = -1,
    @SerialName("login_info") val loginInfo: XhsLoginInfo? = null
)

@Serializable
private data class XhsLoginInfo(
    @SerialName("user_id") val userId: String? = null
)

@Serializable
private data class XhsSmsSendReq(
    val phone: String,
    val zone: String = "86",
    val type: String = "login"
)

@Serializable
private data class XhsSmsLoginReq(
    val phone: String,
    val code: String,
    val zone: String = "86"
)

@Serializable
private data class XhsSimpleResp(
    val success: Boolean = false,
    val code: Int = -1,
    val msg: String = "",
    val data: XhsLoginInfo? = null
)

class XiaohongshuAuthClient(private val client: HttpClient) {
    private val userAgent =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

    private val keyNames = setOf("web_session", "a1", "id_token", "gid", "xsecappid")
    val requiredLoginCookieKeys: Set<String> = setOf("web_session")
    val officialLoginUrl: String = "https://www.xiaohongshu.com/login?redirectPath=https%3A%2F%2Fwww.xiaohongshu.com%2Fexplore"

    suspend fun generateQrCode(): Result<XiaohongshuQrChallenge> = runCatching {
        val rawText = client.post(
            "https://edith.xiaohongshu.com/api/sns/web/v1/login/qrcode/create"
        ) {
            header(HttpHeaders.UserAgent, userAgent)
            header(HttpHeaders.Referrer, "https://www.xiaohongshu.com/")
            header(HttpHeaders.Origin, "https://www.xiaohongshu.com")
            contentType(ContentType.Application.Json)
            setBody(XhsQrCreateReq())
        }.bodyAsText()

        if (!rawText.trimStart().startsWith("{")) {
            error("小红书接口要求网页签名，请在下方官方页直接扫码")
        }
        val resp = HttpClientFactory.sharedJson.decodeFromString<XhsQrCreateResp>(rawText)
        val data = resp.data
        if (!resp.success || data == null || data.qrId.isBlank() || data.url.isBlank()) {
            error(resp.msg.ifBlank { "小红书接口要求网页签名环境，请使用下方内嵌官方登录页扫码" })
        }
        XiaohongshuQrChallenge(
            qrId = data.qrId,
            code = data.code,
            url = data.url
        )
    }

    suspend fun pollQrStatus(challenge: XiaohongshuQrChallenge): QrPollStatus = try {
        val resp = client.get(
            "https://edith.xiaohongshu.com/api/sns/web/v1/login/qrcode/status"
        ) {
            parameter("qr_id", challenge.qrId)
            parameter("code", challenge.code)
            header(HttpHeaders.UserAgent, userAgent)
            header(HttpHeaders.Referrer, "https://www.xiaohongshu.com/")
        }
        val rawText = resp.bodyAsText()
        if (!rawText.trimStart().startsWith("{")) {
            return QrPollStatus.Error("需使用下方内嵌官方登录页完成验证")
        }
        val body = HttpClientFactory.sharedJson.decodeFromString<XhsQrStatusResp>(rawText)
        val data = body.data ?: return QrPollStatus.Error(
            body.msg.ifBlank { "需使用下方内嵌官方登录页完成验证" }
        )
        when (data.codeStatus) {
            0 -> QrPollStatus.WaitingScan
            1 -> QrPollStatus.ScannedWaitingConfirm
            3 -> QrPollStatus.Expired
            2 -> {
                val cookies = CookieUtils.parseSetCookieHeaders(
                    resp.headers.getAll(HttpHeaders.SetCookie).orEmpty()
                )
                if (cookies.isEmpty()) {
                    QrPollStatus.Error("未拿到登录态 Cookie，请使用下方内嵌官方页登录")
                } else {
                    QrPollStatus.Success(
                        PlatformSession(
                            platform = PlatformType.XIAOHONGSHU,
                            cookies = cookies,
                            accountName = data.loginInfo?.userId?.let { "小红书用户(${it.take(8)})" } ?: "小红书账号",
                            accountId = data.loginInfo?.userId,
                            isValid = true
                        )
                    )
                }
            }
            else -> QrPollStatus.Error(body.msg.ifBlank { "扫码状态异常 (code=${body.code})" })
        }
    } catch (_: Throwable) {
        QrPollStatus.Error("请在下方内嵌官方登录页完成扫码")
    }

    suspend fun sendSmsCode(phone: String, zone: String = "86"): SmsSendOutcome {
        val cleanPhone = phone.trim()
        if (cleanPhone.length < 6) return SmsSendOutcome.Failed("请输入有效的手机号")

        return try {
            val rawText = client.post(
                "https://edith.xiaohongshu.com/api/sns/web/v2/login/send_code"
            ) {
                header(HttpHeaders.UserAgent, userAgent)
                header(HttpHeaders.Referrer, "https://www.xiaohongshu.com/")
                header(HttpHeaders.Origin, "https://www.xiaohongshu.com")
                contentType(ContentType.Application.Json)
                setBody(XhsSmsSendReq(phone = cleanPhone, zone = zone))
            }.bodyAsText()

            if (!rawText.trimStart().startsWith("{")) {
                return SmsSendOutcome.RequiresInteractiveVerify(
                    message = "小红书短信验证需在下方官方页完成",
                    loginUrl = officialLoginUrl
                )
            }
            val resp = HttpClientFactory.sharedJson.decodeFromString<XhsSimpleResp>(rawText)
            if (resp.success && resp.code == 0) {
                SmsSendOutcome.Sent(challengeToken = cleanPhone)
            } else {
                SmsSendOutcome.RequiresInteractiveVerify(
                    message = resp.msg.ifBlank { "小红书短信验证需在官方签名环境中完成，请使用下方内嵌登录页" },
                    loginUrl = officialLoginUrl
                )
            }
        } catch (_: Throwable) {
            SmsSendOutcome.RequiresInteractiveVerify(
                message = "小红书短信登录需在官方签名页中完成验证",
                loginUrl = officialLoginUrl
            )
        }
    }

    suspend fun loginWithSms(
        phone: String,
        code: String,
        zone: String = "86"
    ): Result<PlatformSession> = runCatching {
        require(phone.isNotBlank() && code.isNotBlank()) { "请填写手机号与验证码" }
        val resp = client.post("https://edith.xiaohongshu.com/api/sns/web/v2/login/code") {
            header(HttpHeaders.UserAgent, userAgent)
            header(HttpHeaders.Referrer, "https://www.xiaohongshu.com/")
            header(HttpHeaders.Origin, "https://www.xiaohongshu.com")
            contentType(ContentType.Application.Json)
            setBody(XhsSmsLoginReq(phone = phone.trim(), code = code.trim(), zone = zone))
        }
        val rawText = resp.bodyAsText()
        require(rawText.trimStart().startsWith("{")) { "请在下方官方登录页完成短信验证" }
        val body = HttpClientFactory.sharedJson.decodeFromString<XhsSimpleResp>(rawText)
        if (!body.success) {
            error(body.msg.ifBlank { "需在下方内嵌官方登录页完成验证码登录" })
        }
        val cookies = CookieUtils.parseSetCookieHeaders(
            resp.headers.getAll(HttpHeaders.SetCookie).orEmpty()
        )
        require(cookies.keys.any { it in requiredLoginCookieKeys }) {
            "未能获取 web_session，请通过内嵌官方登录页获取"
        }
        PlatformSession(
            platform = PlatformType.XIAOHONGSHU,
            cookies = cookies,
            accountName = body.data?.userId?.let { "小红书用户(${it.take(8)})" } ?: "小红书账号",
            accountId = body.data?.userId,
            isValid = true
        )
    }

    suspend fun verifyCapturedSessionCookies(cookies: Map<String, String>): Result<PlatformSession> = runCatching {
        val rawWebSession = cookies["web_session"]?.trim().orEmpty()
        require(rawWebSession.isNotBlank()) { "未检测到小红书登录凭证 (web_session)" }
        val cookieHeader = cookies.entries.joinToString("; ") { "${it.key}=${it.value}" }

        // Verify via /api/sns/web/v2/user/me so guest `web_session` tokens issued on `/login`
        // never falsely authenticate as a logged-in account.
        val meResp = runCatching {
            client.get("https://edith.xiaohongshu.com/api/sns/web/v2/user/me") {
                header(HttpHeaders.UserAgent, userAgent)
                header(HttpHeaders.Referrer, "https://www.xiaohongshu.com/")
                header(HttpHeaders.Cookie, cookieHeader)
            }.bodyAsText()
        }.getOrNull()

        if (!meResp.isNullOrBlank() && meResp.trimStart().startsWith("{")) {
            val root = runCatching { HttpClientFactory.sharedJson.parseToJsonElement(meResp).jsonObject }.getOrNull()
            val dataObj = root?.get("data")?.let { it as? kotlinx.serialization.json.JsonObject }
            val isGuest = dataObj?.get("guest")?.jsonPrimitive?.booleanOrNull
            val uid = dataObj?.get("user_id")?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            val nickname = dataObj?.get("nickname")?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            if (isGuest == true) {
                error("当前为小红书访客会话，请实际完成扫码或短信登录后再试")
            }
            if (uid != null) {
                return@runCatching PlatformSession(
                    platform = PlatformType.XIAOHONGSHU,
                    cookies = cookies,
                    accountName = nickname ?: "小红书(${uid.take(8)})",
                    accountId = uid,
                    isValid = true
                )
            }
        }

        // Only allow offline/fallback acceptance when signed-in `id_token` is present;
        // guest sessions on xiaohongshu.com do NOT receive `id_token`.
        require(!cookies["id_token"].isNullOrBlank()) {
            "检测到访客会话，尚未完成小红书账号登录"
        }
        buildSessionFromCookies(cookies).getOrThrow()
    }

    fun buildSessionFromCookies(cookies: Map<String, String>): Result<PlatformSession> = runCatching {
        require(cookies.keys.any { it in requiredLoginCookieKeys }) {
            "未检测到小红书登录凭证 (web_session)"
        }
        PlatformSession(
            platform = PlatformType.XIAOHONGSHU,
            cookies = cookies,
            accountName = cookies["webId"]?.take(8)?.let { "小红书用户($it)" } ?: "小红书账号",
            accountId = cookies["webId"],
            isValid = true
        )
    }

    fun importCookie(rawCookie: String): Result<PlatformSession> = runCatching {
        val cookies = CookieUtils.parseCookieHeader(rawCookie)
        require(cookies.isNotEmpty()) { "Cookie 格式无效或为空" }
        val hasCoreKey = cookies.keys.any { it in keyNames }
        require(hasCoreKey) {
            "未检测到小红书关键凭证 (如 web_session / a1 / id_token)，请确认粘贴内容完整"
        }
        PlatformSession(
            platform = PlatformType.XIAOHONGSHU,
            cookies = cookies,
            accountName = cookies["webId"]?.take(8)?.let { "小红书用户($it)" } ?: "小红书已配置凭证",
            accountId = cookies["webId"],
            isValid = true
        )
    }
}
