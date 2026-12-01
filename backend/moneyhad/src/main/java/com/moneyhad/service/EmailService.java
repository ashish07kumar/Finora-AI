package com.moneyhad.service;

import com.moneyhad.exception.EmailDeliveryException;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Transactional email service supporting:
 *  - "brevo": Brevo HTTPS REST API (https://api.brevo.com/v3/smtp/email) for Render/production
 *  - "smtp":  Gmail SMTP via JavaMailSender for local development
 *
 * Never logs API keys, SMTP passwords, or OTP values.
 */
@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);
    private static final String BREVO_API_URL = "https://api.brevo.com/v3/smtp/email";

    private final JavaMailSender mailSender;
    private final RestClient restClient;
    private final String emailProvider;
    private final String smtpSender;
    private final String brevoApiKey;
    private final String brevoSenderEmail;
    private final String brevoSenderName;

    @Autowired
    public EmailService(
            @Autowired(required = false) JavaMailSender mailSender,
            @Value("${email.provider:smtp}") String emailProvider,
            @Value("${spring.mail.username:}") String smtpSender,
            @Value("${brevo.api.key:}") String brevoApiKey,
            @Value("${brevo.sender.email:}") String brevoSenderEmail,
            @Value("${brevo.sender.name:Finora AI}") String brevoSenderName) {
        this.mailSender = mailSender;
        this.emailProvider = emailProvider != null ? emailProvider.trim().toLowerCase() : "smtp";
        this.smtpSender = smtpSender != null ? smtpSender.trim() : "";
        this.brevoApiKey = brevoApiKey != null ? brevoApiKey.trim() : "";
        this.brevoSenderEmail = brevoSenderEmail != null ? brevoSenderEmail.trim() : "";
        this.brevoSenderName = (brevoSenderName != null && !brevoSenderName.isBlank())
                ? brevoSenderName.trim()
                : "Finora AI";

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout((int) Duration.ofSeconds(5).toMillis());
        factory.setReadTimeout((int) Duration.ofSeconds(10).toMillis());
        this.restClient = RestClient.builder().requestFactory(factory).build();
    }

    /**
     * Package-private constructor for unit testing Brevo & SMTP routing with mocked RestClient.
     */
    EmailService(
            JavaMailSender mailSender,
            RestClient restClient,
            String emailProvider,
            String smtpSender,
            String brevoApiKey,
            String brevoSenderEmail,
            String brevoSenderName) {
        this.mailSender = mailSender;
        this.restClient = restClient;
        this.emailProvider = emailProvider != null ? emailProvider.trim().toLowerCase() : "smtp";
        this.smtpSender = smtpSender != null ? smtpSender.trim() : "";
        this.brevoApiKey = brevoApiKey != null ? brevoApiKey.trim() : "";
        this.brevoSenderEmail = brevoSenderEmail != null ? brevoSenderEmail.trim() : "";
        this.brevoSenderName = (brevoSenderName != null && !brevoSenderName.isBlank())
                ? brevoSenderName.trim()
                : "Finora AI";
    }

    public void sendOtpEmail(String toEmail, String otp) {
        sendVerificationOtp(toEmail, otp);
    }

    public void sendVerificationOtp(String toEmail, String otp) {
        String subject = "Finora AI — Verify Your Email Address";
        String html = buildOtpEmailHtml(
                "Verify Your Email Address",
                "Welcome to Finora AI! Use the 6-digit verification code below to activate your account.",
                otp,
                "If you did not create a Finora AI account, you can safely ignore this email."
        );
        String text = "Welcome to Finora AI!\n\nYour email verification OTP is: " + otp
                + "\n\nThis code expires in 5 minutes. Do not share it with anyone.";
        dispatchEmail(toEmail, subject, html, text);
    }

    public void sendPasswordResetOtp(String toEmail, String otp) {
        String subject = "Finora AI — Password Reset Verification Code";
        String html = buildOtpEmailHtml(
                "Reset Your Password",
                "We received a request to reset your Finora AI password. Enter the 6-digit code below to continue.",
                otp,
                "If you did not request a password reset, please ignore this email and review your account security."
        );
        String text = "Finora AI Password Reset\n\nYour password reset OTP is: " + otp
                + "\n\nThis code expires in 5 minutes. Do not share it with anyone.";
        dispatchEmail(toEmail, subject, html, text);
    }

    private void dispatchEmail(String toEmail, String subject, String htmlContent, String textContent) {
        if ("brevo".equals(emailProvider)) {
            sendViaBrevo(toEmail, subject, htmlContent, textContent);
        } else if ("smtp".equals(emailProvider)) {
            sendViaSmtp(toEmail, subject, htmlContent, textContent);
        } else {
            throw new EmailDeliveryException("Unsupported EMAIL_PROVIDER configuration: " + emailProvider);
        }
    }

    private void sendViaBrevo(String toEmail, String subject, String htmlContent, String textContent) {
        if (brevoApiKey.isBlank()) {
            log.error("Email delivery failed: BREVO_API_KEY is not configured.");
            throw new EmailDeliveryException("Email service is not configured (missing Brevo API key).");
        }
        if (brevoSenderEmail.isBlank()) {
            log.error("Email delivery failed: BREVO_SENDER_EMAIL is not configured.");
            throw new EmailDeliveryException("Email service is not configured (missing Brevo sender email).");
        }

        Map<String, Object> body = Map.of(
                "sender", Map.of("name", brevoSenderName, "email", brevoSenderEmail),
                "to", List.of(Map.of("email", toEmail)),
                "subject", subject,
                "htmlContent", htmlContent,
                "textContent", textContent
        );

        try {
            restClient.post()
                    .uri(BREVO_API_URL)
                    .header("api-key", brevoApiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .toBodilessEntity();

            log.info("Transactional email dispatched via Brevo.");
        } catch (HttpClientErrorException e) {
            int status = e.getStatusCode().value();
            if (status == 401 || status == 403) {
                log.error("Brevo authentication failed (HTTP {}). Check BREVO_API_KEY.", status);
                throw new EmailDeliveryException("Email provider authentication failed.", e);
            }
            if (status == 400) {
                log.error("Brevo rejected email request (HTTP 400). Verify BREVO_SENDER_EMAIL is verified in Brevo.");
                throw new EmailDeliveryException("Invalid sender or recipient email configuration.", e);
            }
            if (status == 429) {
                log.warn("Brevo daily/rate quota exceeded (HTTP 429).");
                throw new EmailDeliveryException("Email service rate limit reached. Please try again later.", e);
            }
            log.error("Brevo API client error (HTTP {}).", status);
            throw new EmailDeliveryException("Email delivery rejected by provider (HTTP " + status + ").", e);
        } catch (HttpServerErrorException e) {
            log.error("Brevo API server error (HTTP {}).", e.getStatusCode().value());
            throw new EmailDeliveryException("Email provider is temporarily unavailable.", e);
        } catch (ResourceAccessException e) {
            log.error("Brevo API timeout/network error: {}", e.getMessage());
            throw new EmailDeliveryException("Email provider request timed out.", e);
        }
    }

    private void sendViaSmtp(String toEmail, String subject, String htmlContent, String textContent) {
        if (mailSender == null || smtpSender.isBlank()) {
            log.error("SMTP email delivery failed: mail sender or SPRING_MAIL_USERNAME is not configured.");
            throw new EmailDeliveryException("SMTP email service is not configured.");
        }

        try {
            MimeMessage mime = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mime, true, "UTF-8");
            helper.setFrom(smtpSender);
            helper.setTo(toEmail);
            helper.setSubject(subject);
            helper.setText(textContent, htmlContent);
            mailSender.send(mime);
            log.info("Transactional email dispatched via SMTP.");
        } catch (MailException | jakarta.mail.MessagingException e) {
            log.error("SMTP email delivery failed: {}", e.getClass().getSimpleName());
            throw new EmailDeliveryException("Failed to deliver email via SMTP.", e);
        }
    }

    private String buildOtpEmailHtml(String heading, String intro, String otp, String footerNote) {
        return """
                <!DOCTYPE html>
                <html>
                <body style="margin:0;padding:0;background:#F8FAFC;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;color:#0F172A;">
                  <table width="100%%" cellpadding="0" cellspacing="0" style="padding:32px 16px;">
                    <tr>
                      <td align="center">
                        <table width="100%%" cellpadding="0" cellspacing="0" style="max-width:520px;background:#FFFFFF;border-radius:16px;border:1px solid #E2E8F0;overflow:hidden;">
                          <tr>
                            <td style="background:linear-gradient(135deg,#4F46E5,#7C3AED);padding:24px 28px;color:#FFFFFF;">
                              <div style="font-size:20px;font-weight:800;letter-spacing:-0.02em;">Finora AI</div>
                              <div style="font-size:12px;opacity:0.85;margin-top:4px;">Track Smart. Spend Wisely. Grow Confidently.</div>
                            </td>
                          </tr>
                          <tr>
                            <td style="padding:28px;">
                              <h2 style="margin:0 0 10px;font-size:18px;color:#0F172A;">%s</h2>
                              <p style="margin:0 0 22px;font-size:14px;line-height:1.6;color:#475569;">%s</p>
                              <div style="background:#EEF2FF;border:1px solid #C7D2FE;border-radius:12px;padding:18px;text-align:center;margin-bottom:22px;">
                                <div style="font-size:11px;font-weight:700;letter-spacing:0.1em;text-transform:uppercase;color:#6366F1;margin-bottom:6px;">One-Time Verification Code</div>
                                <div style="font-size:32px;font-weight:800;letter-spacing:0.25em;color:#1E1B4B;">%s</div>
                              </div>
                              <p style="margin:0 0 12px;font-size:12px;color:#64748B;">This code is valid for <strong>5 minutes</strong> and can only be used once. Never share it with anyone.</p>
                              <p style="margin:0;font-size:12px;color:#94A3B8;">%s</p>
                            </td>
                          </tr>
                          <tr>
                            <td style="padding:16px 28px;background:#F8FAFC;border-top:1px solid #E2E8F0;font-size:11px;color:#94A3B8;text-align:center;">
                              Finora AI • Your money. Your future.
                            </td>
                          </tr>
                        </table>
                      </td>
                    </tr>
                  </table>
                </body>
                </html>
                """.formatted(heading, intro, otp, footerNote);
    }
}
