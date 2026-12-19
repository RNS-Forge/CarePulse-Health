package com.meditrack.app.data.remote

import android.util.Log
import com.meditrack.app.BuildConfig
import io.ktor.client.HttpClient
import io.ktor.client.engine.android.Android
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.net.Inet4Address
import java.net.InetAddress
import java.util.Properties
import javax.activation.CommandMap
import javax.activation.MailcapCommandMap
import javax.inject.Inject
import javax.inject.Singleton
import javax.mail.Authenticator
import javax.mail.Message
import javax.mail.PasswordAuthentication
import javax.mail.Session
import javax.mail.Transport
import javax.mail.internet.InternetAddress
import javax.mail.internet.MimeMessage

@Singleton
class EmailService @Inject constructor() {

    companion object {
        private const val TAG = "EmailService"
        private const val RESEND_URL = "https://api.resend.com/emails"
        private const val CONNECT_TIMEOUT_MS = "8000"
    }

    private val jsonParser = Json { ignoreUnknownKeys = true; isLenient = true }

    private val httpClient = HttpClient(Android) {
        install(ContentNegotiation) {
            json(jsonParser)
        }
        install(HttpTimeout) {
            requestTimeoutMillis = 20_000
            connectTimeoutMillis = 10_000
            socketTimeoutMillis = 20_000
        }
    }

    init {
        registerMailcapHandlers()
    }

    private fun isResendConfigured(): Boolean = BuildConfig.RESEND_API_KEY.isNotBlank()

    private fun isSmtpConfigured(): Boolean =
        BuildConfig.SMTP_HOST.isNotBlank() &&
            BuildConfig.SMTP_USERNAME.isNotBlank() &&
            BuildConfig.SMTP_PASSWORD.isNotBlank()

    private fun isConfigured(): Boolean = isResendConfigured() || isSmtpConfigured()

    suspend fun sendOtpEmail(
        toEmail: String,
        otp: String,
        purposeTitle: String,
        purposeSubtitle: String
    ): Result<Unit> {
        val safePurpose = escapeHtml(purposeTitle)
        val safeSub = escapeHtml(purposeSubtitle)
        val safeOtp = escapeHtml(otp)

        val html = """
            <div style="font-family:Segoe UI,Arial,sans-serif;max-width:520px;margin:0 auto;padding:24px;background:#F8F9FA;border-radius:16px;">
              <h2 style="color:#006D77;margin:0 0 8px 0;">CarePulse Health</h2>
              <h3 style="color:#0A2338;margin:0 0 12px 0;">$safePurpose</h3>
              <p style="color:#475569;font-size:15px;line-height:1.5;">$safeSub</p>
              <div style="margin:24px 0;padding:18px;background:#FFFFFF;border:1px solid #CBE5E7;border-radius:12px;text-align:center;">
                <span style="font-size:32px;font-weight:700;letter-spacing:8px;color:#006D77;">$safeOtp</span>
              </div>
              <p style="color:#64748B;font-size:13px;">This verification code expires in 10 minutes. If you did not request this, you can safely ignore this email.</p>
            </div>
        """.trimIndent()

        return sendEmail(
            toEmail = toEmail,
            subject = "CarePulse Health — $purposeTitle ($otp)",
            htmlBody = html
        )
    }

    suspend fun sendOutOfStockEmail(
        toEmail: String,
        medicineName: String,
        dosage: String
    ): Result<Unit> {
        val safeName = escapeHtml(medicineName)
        val safeDosage = escapeHtml(dosage)

        val html = """
            <div style="font-family:Segoe UI,Arial,sans-serif;max-width:540px;margin:0 auto;padding:24px;background:#F8F9FA;border-radius:16px;">
              <h2 style="color:#006D77;margin:0 0 8px 0;">CarePulse Health</h2>
              <h3 style="color:#DC2626;margin:0 0 12px 0;">Out of Stock Alert: $safeName</h3>
              <div style="background:#FFFFFF;border:1px solid #FECACA;border-radius:12px;padding:18px;margin-bottom:16px;">
                <p style="color:#0A2338;font-size:15px;margin:0 0 8px 0;">
                  Your remaining stock for <strong>$safeName</strong> ($safeDosage) has reached <strong>0</strong>.
                </p>
                <p style="color:#475569;font-size:14px;margin:0;">
                  Open CarePulse Health to reorder from quick-commerce pharmacies and restock your schedule.
                </p>
              </div>
              <p style="color:#64748B;font-size:12px;margin:0;">Automated alert from CarePulse Health.</p>
            </div>
        """.trimIndent()

        return sendEmail(
            toEmail = toEmail,
            subject = "CarePulse Health Refill Needed: $medicineName is Out of Stock",
            htmlBody = html
        )
    }

    suspend fun sendWeeklyReportEmail(
        toEmail: String,
        displayName: String,
        takenCount: Int,
        missedCount: Int,
        adherencePercent: Float,
        medicineLines: List<String>
    ): Result<Unit> {
        val safeUser = escapeHtml(displayName.ifBlank { "there" })
        val total = takenCount + missedCount
        val medRows = if (medicineLines.isEmpty()) {
            "<li style=\"color:#64748B;\">No completed doses recorded in the past 7 days.</li>"
        } else {
            medicineLines.joinToString("\n") { line ->
                "<li style=\"margin-bottom:6px;color:#0A2338;\">${escapeHtml(line)}</li>"
            }
        }

        val html = """
            <div style="font-family:Segoe UI,Arial,sans-serif;max-width:560px;margin:0 auto;padding:24px;background:#F8F9FA;border-radius:16px;">
              <h2 style="color:#006D77;margin:0 0 6px 0;">CarePulse Health</h2>
              <h3 style="color:#0A2338;margin:0 0 14px 0;">Weekly Medicine Adherence Report</h3>
              <p style="color:#475569;font-size:15px;">Hi $safeUser, here is your 7-day medication summary:</p>
              <div style="background:#FFFFFF;border:1px solid #CBE5E7;border-radius:12px;padding:18px;margin:16px 0;">
                <p style="margin:0 0 8px 0;font-size:16px;color:#0A2338;">
                  <strong>Adherence Rate:</strong> <span style="color:#006D77;">${"%.1f".format(adherencePercent)}%</span>
                </p>
                <p style="margin:0;font-size:14px;color:#475569;">
                  Taken: <strong>$takenCount</strong> &nbsp;|&nbsp; Missed: <strong>$missedCount</strong> &nbsp;|&nbsp; Total: <strong>$total</strong>
                </p>
              </div>
              <h4 style="color:#006D77;margin:16px 0 8px 0;">Per-Medicine Summary</h4>
              <ul style="padding-left:20px;margin:0 0 16px 0;">$medRows</ul>
              <p style="color:#64748B;font-size:12px;margin:0;">Stay consistent with CarePulse Health.</p>
            </div>
        """.trimIndent()

        return sendEmail(
            toEmail = toEmail,
            subject = "CarePulse Health — Your Weekly Adherence Report (${"%.0f".format(adherencePercent)}%)",
            htmlBody = html
        )
    }

    suspend fun sendEmail(
        toEmail: String,
        subject: String,
        htmlBody: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConfigured()) {
            return@withContext Result.failure(
                IllegalStateException("Email credentials are not configured in secrets.properties")
            )
        }
        val cleanRecipient = toEmail.trim()
        if (cleanRecipient.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Recipient email is required"))
        }

        // 1. Primary HTTPS transport via Resend API (works over port 443 on all Wi-Fi/firewalls)
        var resendError: Throwable? = null
        if (isResendConfigured()) {
            val resendResult = sendViaResend(cleanRecipient, subject, htmlBody)
            if (resendResult.isSuccess) {
                return@withContext Result.success(Unit)
            }
            resendError = resendResult.exceptionOrNull()
            val msg = resendError?.message.orEmpty()
            Log.w(TAG, "Resend HTTPS email failed: $msg")
            if (msg.contains("Unable to resolve host", ignoreCase = true) ||
                msg.contains("No address associated with hostname", ignoreCase = true)
            ) {
                return@withContext Result.failure(
                    IllegalStateException("No internet/DNS connection on this device or emulator. Check Wi-Fi/Mobile Data (or Cold Boot the emulator) and try again.", resendError)
                )
            }
        }

        // 2. Fallback to direct SMTP if configured
        if (isSmtpConfigured()) {
            val smtpResult = sendViaSmtp(cleanRecipient, subject, htmlBody)
            if (smtpResult.isSuccess) {
                return@withContext Result.success(Unit)
            }
            return@withContext Result.failure(
                resendError ?: smtpResult.exceptionOrNull() ?: IllegalStateException("Failed to send email")
            )
        }

        Result.failure(resendError ?: IllegalStateException("Failed to send email"))
    }

    private suspend fun sendViaResend(
        toEmail: String,
        subject: String,
        htmlBody: String
    ): Result<Unit> = runCatching {
        val fromHeader = BuildConfig.RESEND_FROM.trim()
            .ifBlank { BuildConfig.SMTP_FROM.trim() }
            .ifBlank { "CarePulse Health <connect@thechemicalbrothers.in>" }

        val payload = buildJsonObject {
            put("from", fromHeader)
            put("to", buildJsonArray { add(toEmail) })
            put("subject", subject)
            put("html", htmlBody)
        }

        val response = httpClient.post(RESEND_URL) {
            contentType(ContentType.Application.Json)
            header(HttpHeaders.Authorization, "Bearer ${BuildConfig.RESEND_API_KEY.trim()}")
            setBody(payload)
        }
        val bodyText = response.bodyAsText()
        if (!response.status.isSuccess()) {
            val apiMsg = runCatching {
                jsonParser.parseToJsonElement(bodyText).jsonObject["message"]?.jsonPrimitive?.contentOrNull
            }.getOrNull()
            throw IllegalStateException(
                apiMsg ?: "Resend email failed (HTTP ${response.status.value})"
            )
        }
    }

    private fun sendViaSmtp(
        cleanRecipient: String,
        subject: String,
        htmlBody: String
    ): Result<Unit> {
        val host = BuildConfig.SMTP_HOST.trim()
        val configuredPort = BuildConfig.SMTP_PORT.trim().ifBlank { "587" }
        val username = BuildConfig.SMTP_USERNAME.trim()
        val password = if (host.contains("gmail", ignoreCase = true)) {
            BuildConfig.SMTP_PASSWORD.replace(" ", "").trim()
        } else {
            BuildConfig.SMTP_PASSWORD
        }
        val fromAddress = BuildConfig.SMTP_FROM.trim().ifBlank { username }
        val connectHost = resolvePreferredIpv4(host)

        val attempts = buildList {
            if (configuredPort == "465") {
                add(SmtpAttempt(connectHost, host, "465", useSsl = true))
                add(SmtpAttempt(connectHost, host, "587", useSsl = false))
            } else {
                add(SmtpAttempt(connectHost, host, configuredPort, useSsl = false))
                add(SmtpAttempt(connectHost, host, "465", useSsl = true))
            }
            if (connectHost != host) {
                add(SmtpAttempt(host, host, "465", useSsl = true))
            }
        }

        var lastError: Throwable? = null
        val oldClassLoader = Thread.currentThread().contextClassLoader
        try {
            Thread.currentThread().contextClassLoader = MimeMessage::class.java.classLoader
            for (attempt in attempts) {
                val res = runCatching {
                    sendViaAttempt(
                        attempt = attempt,
                        username = username,
                        password = password,
                        fromAddress = fromAddress,
                        toEmail = cleanRecipient,
                        subject = subject,
                        htmlBody = htmlBody
                    )
                }
                if (res.isSuccess) {
                    return Result.success(Unit)
                }
                lastError = res.exceptionOrNull()
                Log.w(TAG, "SMTP attempt ${attempt.connectHost}:${attempt.port} (ssl=${attempt.useSsl}) failed: ${lastError?.message}")
            }
        } finally {
            Thread.currentThread().contextClassLoader = oldClassLoader
        }

        val errMsg = lastError?.message.orEmpty()
        val friendlyMessage = if (
            errMsg.contains("timeout", ignoreCase = true) ||
            errMsg.contains("Couldn't connect", ignoreCase = true) ||
            errMsg.contains("ConnectException", ignoreCase = true)
        ) {
            "Could not reach $host (ports 587 & 465 timed out). Your Wi-Fi/emulator firewall may block SMTP — try mobile hotspot or a less restrictive network."
        } else {
            lastError?.message ?: "Failed to send email"
        }
        return Result.failure(IllegalStateException(friendlyMessage, lastError))
    }

    private fun sendViaAttempt(
        attempt: SmtpAttempt,
        username: String,
        password: String,
        fromAddress: String,
        toEmail: String,
        subject: String,
        htmlBody: String
    ) {
        val props = Properties().apply {
            put("mail.smtp.auth", "true")
            put("mail.smtp.host", attempt.connectHost)
            put("mail.smtp.port", attempt.port)
            put("mail.smtp.ssl.trust", attempt.tlsHost)
            put("mail.smtp.ssl.protocols", "TLSv1.2 TLSv1.3")
            put("mail.smtp.connectiontimeout", CONNECT_TIMEOUT_MS)
            put("mail.smtp.timeout", CONNECT_TIMEOUT_MS)
            put("mail.smtp.writetimeout", CONNECT_TIMEOUT_MS)
            if (attempt.useSsl) {
                put("mail.smtp.ssl.enable", "true")
                put("mail.smtp.socketFactory.port", attempt.port)
                put("mail.smtp.socketFactory.class", "javax.net.ssl.SSLSocketFactory")
                put("mail.smtp.socketFactory.fallback", "false")
            } else {
                put("mail.smtp.starttls.enable", "true")
                put("mail.smtp.starttls.required", "true")
            }
        }

        val session = Session.getInstance(
            props,
            object : Authenticator() {
                override fun getPasswordAuthentication(): PasswordAuthentication {
                    return PasswordAuthentication(username, password)
                }
            }
        )

        val message = MimeMessage(session).apply {
            setFrom(InternetAddress(fromAddress, "CarePulse Health"))
            setRecipients(Message.RecipientType.TO, InternetAddress.parse(toEmail))
            this.subject = subject
            setContent(htmlBody, "text/html; charset=utf-8")
            saveChanges()
        }
        Transport.send(message)
    }

    private fun resolvePreferredIpv4(host: String): String {
        return runCatching {
            InetAddress.getAllByName(host)
                .firstOrNull { it is Inet4Address }
                ?.hostAddress
                ?: host
        }.getOrDefault(host)
    }

    private fun registerMailcapHandlers() {
        runCatching {
            val mc = CommandMap.getDefaultCommandMap() as? MailcapCommandMap ?: return
            mc.addMailcap("text/html;; x-java-content-handler=com.sun.mail.handlers.text_html")
            mc.addMailcap("text/plain;; x-java-content-handler=com.sun.mail.handlers.text_plain")
            mc.addMailcap("multipart/*;; x-java-content-handler=com.sun.mail.handlers.multipart_mixed")
            CommandMap.setDefaultCommandMap(mc)
        }
    }

    private fun escapeHtml(text: String): String =
        text.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")

    private data class SmtpAttempt(
        val connectHost: String,
        val tlsHost: String,
        val port: String,
        val useSsl: Boolean
    )
}
