package com.meditrack.app.data.remote

import com.meditrack.app.BuildConfig
import java.util.Properties
import javax.inject.Inject
import javax.inject.Singleton
import javax.mail.Authenticator
import javax.mail.Message
import javax.mail.PasswordAuthentication
import javax.mail.Session
import javax.mail.Transport
import javax.mail.internet.InternetAddress
import javax.mail.internet.MimeMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Singleton
class EmailService @Inject constructor() {

    private fun isConfigured(): Boolean =
        BuildConfig.SMTP_HOST.isNotBlank() &&
            BuildConfig.SMTP_USERNAME.isNotBlank() &&
            BuildConfig.SMTP_PASSWORD.isNotBlank()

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
                IllegalStateException("SMTP credentials are not configured in secrets.properties")
            )
        }
        val cleanRecipient = toEmail.trim()
        if (cleanRecipient.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Recipient email is required"))
        }

        runCatching {
            val props = Properties().apply {
                put("mail.smtp.auth", "true")
                put("mail.smtp.starttls.enable", "true")
                put("mail.smtp.host", BuildConfig.SMTP_HOST)
                put("mail.smtp.port", BuildConfig.SMTP_PORT.ifBlank { "587" })
                put("mail.smtp.ssl.trust", BuildConfig.SMTP_HOST)
                put("mail.smtp.connectiontimeout", "15000")
                put("mail.smtp.timeout", "15000")
            }

            val session = Session.getInstance(
                props,
                object : Authenticator() {
                    override fun getPasswordAuthentication(): PasswordAuthentication {
                        return PasswordAuthentication(
                            BuildConfig.SMTP_USERNAME,
                            BuildConfig.SMTP_PASSWORD
                        )
                    }
                }
            )

            val fromAddress = BuildConfig.SMTP_FROM.ifBlank { BuildConfig.SMTP_USERNAME }
            val message = MimeMessage(session).apply {
                setFrom(InternetAddress(fromAddress, "CarePulse Health"))
                setRecipients(Message.RecipientType.TO, InternetAddress.parse(cleanRecipient))
                this.subject = subject
                setContent(htmlBody, "text/html; charset=utf-8")
            }
            Transport.send(message)
        }
    }

    private fun escapeHtml(text: String): String =
        text.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
}
