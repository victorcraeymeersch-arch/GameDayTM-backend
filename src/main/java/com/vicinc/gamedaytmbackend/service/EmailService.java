package com.vicinc.gamedaytmbackend.service;

import com.vicinc.gamedaytmbackend.config.AppProperties;
import jakarta.mail.internet.MimeMessage;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service
public class EmailService {

    public static final String STATUS_SENT = "SENT";
    public static final String STATUS_NOT_CONFIGURED = "NOT_CONFIGURED";
    public static final String STATUS_FAILED = "FAILED";

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    private static final String SUBJECT = "Welkom bij GameDay™ — Activeer je spelersaccount";

    private final JavaMailSender mailSender;
    private final AppProperties appProperties;
    private final String mailHost;
    private final HttpClient httpClient;

    @Autowired
    public EmailService(
            @Autowired(required = false) JavaMailSender mailSender,
            AppProperties appProperties,
            @Value("${spring.mail.host:}") String mailHost
    ) {
        this(
                mailSender,
                appProperties,
                mailHost,
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build()
        );
    }

    EmailService(
            JavaMailSender mailSender,
            AppProperties appProperties,
            String mailHost,
            HttpClient httpClient
    ) {
        this.mailSender = mailSender;
        this.appProperties = appProperties;
        this.mailHost = mailHost;
        this.httpClient = httpClient;
    }

    public EmailDispatchResult sendActivationInvite(
            String toEmail,
            String displayName,
            String username,
            String activationUrl
    ) {
        if (toEmail == null || toEmail.isBlank()) {
            return new EmailDispatchResult(
                    false,
                    STATUS_NOT_CONFIGURED,
                    "Geen e-mailadres opgegeven; deel de activatielink handmatig."
            );
        }

        String trimmedTo = toEmail.trim();
        String safeDisplayName = (displayName != null && !displayName.isBlank()) ? displayName.trim() : username;
        String safeUsername = (username != null && !username.isBlank()) ? username.trim() : "speler";
        String plainText = buildPlainTextBody(safeDisplayName, safeUsername, activationUrl);
        String htmlBody = buildHtmlBody(safeDisplayName, safeUsername, activationUrl);

        String apiKey = trimToNull(appProperties.getMailApiKey());
        if (apiKey != null) {
            return sendViaResendHttpApi(trimmedTo, safeUsername, activationUrl, plainText, htmlBody, apiKey);
        }

        if (mailSender != null && mailHost != null && !mailHost.isBlank()) {
            return sendViaSmtp(trimmedTo, plainText, htmlBody);
        }

        log.info(
                "Geen e-mailprovider geconfigureerd (MAIL_API_KEY en MAIL_HOST leeg). Activatielink voor @{}: {}",
                safeUsername,
                activationUrl
        );
        return new EmailDispatchResult(
                false,
                STATUS_NOT_CONFIGURED,
                "E-mail is niet geconfigureerd (stel MAIL_API_KEY + MAIL_FROM in op Render of configureer SMTP); deel de activatielink handmatig."
        );
    }

    private EmailDispatchResult sendViaResendHttpApi(
            String toEmail,
            String username,
            String activationUrl,
            String plainText,
            String htmlBody,
            String apiKey
    ) {
        try {
            String fromAddress = formatSenderAddress(appProperties.getMailFrom());
            String payloadJson = OBJECT_MAPPER.writeValueAsString(Map.of(
                    "from", fromAddress,
                    "to", List.of(toEmail),
                    "subject", SUBJECT,
                    "html", htmlBody,
                    "text", plainText
            ));

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(appProperties.getMailApiUrl()))
                    .timeout(Duration.ofSeconds(10))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(payloadJson))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            int status = response.statusCode();
            if (status >= 200 && status < 300) {
                log.info("Activatie-e-mail via Resend API verstuurd naar {} (@{})", toEmail, username);
                return new EmailDispatchResult(
                        true,
                        STATUS_SENT,
                        "Activatie-e-mail verstuurd naar " + toEmail + "."
                );
            }

            String apiError = extractApiError(response.body(), status);
            log.warn(
                    "Resend API retourneerde status {} voor {} (@{}): {}. Activatielink: {}",
                    status,
                    toEmail,
                    username,
                    apiError,
                    activationUrl
            );
            return new EmailDispatchResult(
                    false,
                    STATUS_FAILED,
                    "E-mail API weigerde verzending (" + status + "): " + apiError + "; deel de activatielink handmatig."
            );
        } catch (Exception ex) {
            if (ex instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            String reason = ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName();
            log.warn("Verzenden via Resend API naar {} (@{}) mislukt: {}", toEmail, username, reason);
            return new EmailDispatchResult(
                    false,
                    STATUS_FAILED,
                    "E-mail API fout: " + reason + "; deel de activatielink handmatig."
            );
        }
    }

    private EmailDispatchResult sendViaSmtp(String toEmail, String plainText, String htmlBody) {
        try {
            String from = trimToNull(appProperties.getMailFrom());
            try {
                MimeMessage mimeMessage = mailSender.createMimeMessage();
                MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, "UTF-8");
                if (from != null) {
                    helper.setFrom(from);
                }
                helper.setTo(toEmail);
                helper.setSubject(SUBJECT);
                helper.setText(plainText, htmlBody);
                mailSender.send(mimeMessage);
            } catch (NoSuchMethodError | UnsupportedOperationException fallbackEx) {
                SimpleMailMessage message = new SimpleMailMessage();
                if (from != null) {
                    message.setFrom(from);
                }
                message.setTo(toEmail);
                message.setSubject(SUBJECT);
                message.setText(plainText);
                mailSender.send(message);
            }
            log.info("Activatie-e-mail via SMTP verstuurd naar {}", toEmail);
            return new EmailDispatchResult(
                    true,
                    STATUS_SENT,
                    "Activatie-e-mail verstuurd naar " + toEmail + " (via SMTP)."
            );
        } catch (Exception ex) {
            String reason = ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName();
            log.warn("Verzenden van activatie-e-mail via SMTP naar {} mislukt: {}", toEmail, reason);
            return new EmailDispatchResult(
                    false,
                    STATUS_FAILED,
                    "SMTP-verzending mislukt (" + reason + "); deel de activatielink handmatig."
            );
        }
    }

    private static String formatSenderAddress(String configuredFrom) {
        String from = trimToNull(configuredFrom);
        if (from == null) {
            return "GameDay™ <noreply@gamedaytm.local>";
        }
        if (from.contains("<") && from.contains(">")) {
            return from;
        }
        return "GameDay™ <" + from + ">";
    }

    private static String extractApiError(String responseBody, int statusCode) {
        if (responseBody == null || responseBody.isBlank()) {
            return "HTTP " + statusCode;
        }
        try {
            JsonNode node = OBJECT_MAPPER.readTree(responseBody);
            if (node != null) {
                JsonNode messageNode = node.get("message");
                if (messageNode != null && !messageNode.isNull() && !messageNode.asString("").isBlank()) {
                    return messageNode.asString();
                }
                JsonNode errorNode = node.get("error");
                if (errorNode != null && !errorNode.isNull()) {
                    if (errorNode.isString() && !errorNode.asString("").isBlank()) {
                        return errorNode.asString();
                    }
                    if (errorNode.has("message")) {
                        return errorNode.get("message").asString("HTTP " + statusCode);
                    }
                }
            }
        } catch (Exception ignored) {
            // fallback to plain body excerpt
        }
        String trimmed = responseBody.trim();
        return trimmed.length() > 220 ? trimmed.substring(0, 220) + "..." : trimmed;
    }

    private static String buildPlainTextBody(String displayName, String username, String activationUrl) {
        return """
                Hoi %s,

                Je bent uitgenodigd voor het GameDay™ weekend!
                Gebruikersnaam: @%s

                Open de onderstaande link om je account te activeren, je wachtwoord in te stellen en akkoord te gaan met de spelregels / voorwaarden:
                %s

                Veel succes en veel plezier!
                Team GameDay™
                """.formatted(displayName, username, activationUrl);
    }

    private static String buildHtmlBody(String displayName, String username, String activationUrl) {
        String safeName = escapeHtml(displayName);
        String safeUser = escapeHtml(username);
        String safeUrl = escapeHtml(activationUrl);
        return """
                <!DOCTYPE html>
                <html lang="nl">
                <body style="margin:0;padding:24px;background-color:#0f172a;font-family:Arial,Helvetica,sans-serif;color:#e2e8f0;">
                  <div style="max-width:560px;margin:0 auto;background:#1e293b;border:1px solid #334155;border-radius:12px;padding:28px;">
                    <h1 style="margin:0 0 12px 0;font-size:22px;color:#38bdf8;">Welkom bij GameDay™</h1>
                    <p style="margin:0 0 14px 0;font-size:15px;line-height:1.5;">Hoi <strong>%s</strong>,</p>
                    <p style="margin:0 0 14px 0;font-size:15px;line-height:1.5;">
                      Je bent uitgenodigd als speler (<strong>@%s</strong>) voor het GameDay™ weekend!
                      Klik op de knop hieronder om je account te activeren, een wachtwoord te kiezen en akkoord te gaan met de voorwaarden.
                    </p>
                    <p style="margin:24px 0;">
                      <a href="%s" style="display:inline-block;padding:12px 22px;background:#10b981;color:#0f172a;font-weight:bold;text-decoration:none;border-radius:8px;">
                        Account activeren
                      </a>
                    </p>
                    <p style="margin:0 0 8px 0;font-size:13px;color:#94a3b8;">Werkt de knop niet? Kopieer deze link in je browser:</p>
                    <p style="margin:0;font-size:12px;word-break:break-all;color:#38bdf8;">%s</p>
                  </div>
                </body>
                </html>
                """.formatted(safeName, safeUser, safeUrl, safeUrl);
    }

    private static String escapeHtml(String value) {
        if (value == null) {
            return "";
        }
        return value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public record EmailDispatchResult(boolean sent, String emailStatus, String statusMessage) {
    }
}
