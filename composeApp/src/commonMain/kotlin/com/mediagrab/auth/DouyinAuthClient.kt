package com.mediagrab.auth

import com.mediagrab.model.PlatformSession
import com.mediagrab.model.PlatformType
import com.mediagrab.network.HttpClientFactory
import io.ktor.client.HttpClient
import io.ktor.client.request.forms.submitForm
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.parameters
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

data class DouyinQrChallenge(
    val token: String,
    val qrcodeIndexUrl: String
)

@Serializable
private data class DyQrResp(
    @SerialName("error_code") val errorCode: Int = -1,
    val description: String = "",
    val data: DyQrData? = null
)

@Serializable
private data class DyQrData(
    val token: String = "",
    @SerialName("qrcode_index_url") val qrcodeIndexUrl: String = ""
)

@Serializable
private data class DyQrStatusResp(
    @SerialName("error_code") val errorCode: Int = -1,
    val description: String = "",
    val data: DyQrStatusData? = null
)

@Serializable
private data class DyQrStatusData(
    val status: String = "",
    @SerialName("redirect_url") val redirectUrl: String = ""
)

@Serializable
private data class DySmsResp(
    @SerialName("error_code") val errorCode: Int = -1,
    val message: String = "",
    val data: DySmsData? = null
)

@Serializable
private data class DySmsData(
    val description: String = "",
    @SerialName("user_id") val userId: Long? = null,
    val name: String? = null
)

class DouyinAuthClient(private val client: HttpClient) {
    private val userAgent =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

    private val keyNames = setOf("sessionid", "sid_tt", "uid_tt", "ttwid", "odin_tt", "passport_csrf_token")
    val requiredLoginCookieKeys: Set<String> = setOf("sessionid", "sid_tt", "uid_tt")
    val officialLoginUrl: String = "https://sso.douyin.com/login/?service=https%3A%2F%2Fwww.douyin.com"

    suspend fun generateQrCode(): Result<DouyinQrChallenge> = runCatching {
        val rawText = client.get("https://sso.douyin.com/get_qrcode/") {
            parameter("service", "https://www.douyin.com")
            parameter("need_logo", "false")
            parameter("aid", "6383")
            header(HttpHeaders.UserAgent, userAgent)
            header(HttpHeaders.Referrer, "https://www.douyin.com/")
        }.bodyAsText()

        if (!rawText.trimStart().startsWith("{")) {
            error("抖音接口需要网页安全签名，请直接在下方官方页内完成扫码登录")
        }
        val resp = HttpClientFactory.sharedJson.decodeFromString<DyQrResp>(rawText)
        val data = resp.data
        if (resp.errorCode != 0 || data == null || data.token.isBlank() || data.qrcodeIndexUrl.isBlank()) {
            error(resp.description.ifBlank { "抖音接口要求官方会话验证，请在下方官方页完成扫码" })
        }
        DouyinQrChallenge(
            token = data.token,
            qrcodeIndexUrl = data.qrcodeIndexUrl
        )
    }

    suspend fun pollQrStatus(challenge: DouyinQrChallenge): QrPollStatus = try {
        val resp = client.get("https://sso.douyin.com/check_qrconnect/") {
            parameter("service", "https://www.douyin.com")
            parameter("token", challenge.token)
            parameter("aid", "6383")
            header(HttpHeaders.UserAgent, userAgent)
            header(HttpHeaders.Referrer, "https://www.douyin.com/")
        }
        val rawText = resp.bodyAsText()
        if (!rawText.trimStart().startsWith("{")) {
            return QrPollStatus.Error("抖音需要安全验证，请在下方官方登录页操作")
        }
        val body = HttpClientFactory.sharedJson.decodeFromString<DyQrStatusResp>(rawText)
        val status = body.data?.status.orEmpty()
        when (status) {
            "1", "new" -> QrPollStatus.WaitingScan
            "2", "scanned" -> QrPollStatus.ScannedWaitingConfirm
            "5", "expired" -> QrPollStatus.Expired
            "3", "confirmed" -> {
                val cookies = linkedMapOf<String, String>()
                cookies.putAll(CookieUtils.parseSetCookieHeaders(resp.headers.getAll(HttpHeaders.SetCookie).orEmpty()))
                val redirectUrl = body.data?.redirectUrl.orEmpty()
                if (redirectUrl.isNotBlank()) {
                    runCatching {
                        val redirectResp = client.get(redirectUrl) {
                            header(HttpHeaders.UserAgent, userAgent)
                        }
                        cookies.putAll(
                            CookieUtils.parseSetCookieHeaders(
                                redirectResp.headers.getAll(HttpHeaders.SetCookie).orEmpty()
                            )
                        )
                    }
                }
                if (cookies.isEmpty()) {
                    QrPollStatus.Error("未获取完整会话 Cookie，请使用下方官方页登录")
                } else {
                    QrPollStatus.Success(
                        PlatformSession(
                            platform = PlatformType.DOUYIN,
                            cookies = cookies,
                            accountName = cookies["uid_tt"]?.take(8)?.let { "抖音用户($it...)" } ?: "抖音已登录",
                            accountId = cookies["uid_tt"],
                            isValid = true
                        )
                    )
                }
            }
            else -> QrPollStatus.Error(body.description.ifBlank { "请在下方官方登录页扫码" })
        }
    } catch (_: Throwable) {
        QrPollStatus.Error("请在下方官方登录页完成扫码")
    }

    suspend fun sendSmsCode(phone: String): SmsSendOutcome {
        val cleanPhone = phone.trim()
        if (cleanPhone.length < 6) return SmsSendOutcome.Failed("请输入有效的手机号")
        return try {
            val rawText = client.submitForm(
                url = "https://sso.douyin.com/send_activation_code/v2/",
                formParameters = parameters {
                    append("mobile", "+86$cleanPhone")
                    append("type", "24")
                    append("aid", "6383")
                    append("mix_mode", "0")
                }
            ) {
                header(HttpHeaders.UserAgent, userAgent)
                header(HttpHeaders.Referrer, "https://www.douyin.com/")
            }.bodyAsText()

            if (!rawText.trimStart().startsWith("{")) {
                return SmsSendOutcome.RequiresInteractiveVerify(
                    message = "抖音短信验证需官方页面安全校验，请在下方直接登录",
                    loginUrl = officialLoginUrl
                )
            }
            val resp = HttpClientFactory.sharedJson.decodeFromString<DySmsResp>(rawText)
            if (resp.errorCode == 0) {
                SmsSendOutcome.Sent(challengeToken = cleanPhone)
            } else {
                SmsSendOutcome.RequiresInteractiveVerify(
                    message = resp.data?.description?.ifBlank { null }
                        ?: "抖音短信发送需风控签名与滑块校验，请在下方官方页直接完成",
                    loginUrl = officialLoginUrl
                )
            }
        } catch (_: Throwable) {
            SmsSendOutcome.RequiresInteractiveVerify(
                message = "抖音短信登录需在下方官方页安全环境中完成",
                loginUrl = officialLoginUrl
            )
        }
    }

    suspend fun loginWithSms(phone: String, code: String): Result<PlatformSession> = runCatching {
        require(phone.isNotBlank() && code.isNotBlank()) { "请填写手机号与验证码" }
        val resp = client.submitForm(
            url = "https://sso.douyin.com/quick_login/v2/",
            formParameters = parameters {
                append("mobile", "+86${phone.trim()}")
                append("code", code.trim())
                append("aid", "6383")
                append("mix_mode", "0")
            }
        ) {
            header(HttpHeaders.UserAgent, userAgent)
            header(HttpHeaders.Referrer, "https://www.douyin.com/")
        }
        val rawText = resp.bodyAsText()
        require(rawText.trimStart().startsWith("{")) { "请在下方官方登录页完成短信验证" }
        val body = HttpClientFactory.sharedJson.decodeFromString<DySmsResp>(rawText)
        if (body.errorCode != 0) {
            error(body.data?.description?.ifBlank { null } ?: "请在下方官方登录页完成短信验证")
        }
        val cookies = CookieUtils.parseSetCookieHeaders(resp.headers.getAll(HttpHeaders.SetCookie).orEmpty())
        require(cookies.keys.any { it in requiredLoginCookieKeys }) {
            "未能获取登录态 Cookie"
        }
        PlatformSession(
            platform = PlatformType.DOUYIN,
            cookies = cookies,
            accountName = body.data?.name ?: cookies["uid_tt"]?.take(8)?.let { "抖音用户($it...)" } ?: "抖音已登录",
            accountId = body.data?.userId?.toString() ?: cookies["uid_tt"],
            isValid = true
        )
    }

    fun buildSessionFromCookies(cookies: Map<String, String>): Result<PlatformSession> = runCatching {
        require(cookies.keys.any { it in requiredLoginCookieKeys }) {
            "未检测到抖音登录凭证 (sessionid / sid_tt)"
        }
        PlatformSession(
            platform = PlatformType.DOUYIN,
            cookies = cookies,
            accountName = cookies["uid_tt"]?.take(8)?.let { "抖音用户($it...)" } ?: "抖音已登录",
            accountId = cookies["uid_tt"],
            isValid = true
        )
    }

    fun importCookie(rawCookie: String): Result<PlatformSession> = runCatching {
        val cookies = CookieUtils.parseCookieHeader(rawCookie)
        require(cookies.isNotEmpty()) { "Cookie 格式无效或为空" }
        val hasCoreKey = cookies.keys.any { it in keyNames }
        require(hasCoreKey) {
            "未检测到抖音关键凭证 (如 sessionid / ttwid / uid_tt)，请确认粘贴内容完整"
        }
        PlatformSession(
            platform = PlatformType.DOUYIN,
            cookies = cookies,
            accountName = cookies["uid_tt"]?.take(8)?.let { "抖音用户($it...)" } ?: "抖音已配置凭证",
            accountId = cookies["uid_tt"],
            isValid = true
        )
    }
}
