package com.smartmart.auth.service;

import java.util.List;
import java.util.Map;

import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.HtmlUtils;

/**
 * Emails the reset link through Brevo's transactional email API
 * (POST /v3/smtp/email over HTTPS, authenticated with the {@code api-key} header).
 * <p>
 * Adapter pattern (GUIDELINES.md section 5.8): it adapts Brevo's JSON API to our
 * {@link PasswordResetMailer} interface. Brevo's request format, header and
 * errors stay inside this class; a failure leaves it only as {@link MailNotSentException}.
 */
class BrevoPasswordResetMailer implements PasswordResetMailer {

    static final String SUBJECT = "Reset your SmartMart password";

    private final RestClient client;
    private final MailSettings settings;

    BrevoPasswordResetMailer(RestClient client, MailSettings settings) {
        this.client = client;
        this.settings = settings;
    }

    @Override
    public void send(String email, String fullName, String link) {
        Map<String, Object> message = Map.of(
                "sender", Map.of("name", settings.fromName(), "email", settings.from()),
                "to", List.of(Map.of("email", email, "name", fullName)),
                "subject", SUBJECT,
                "textContent", text(fullName, link),
                "htmlContent", html(fullName, link));
        try {
            client.post().uri("/smtp/email")
                    .header("api-key", settings.brevoApiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(message)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException e) {
            throw new MailNotSentException("Brevo did not accept the password reset email", e);
        }
    }

    static String text(String fullName, String link) {
        return "Hello " + fullName + ",\n\n"
                + "Someone asked to reset your SmartMart password. Open this link to choose a new one:\n\n"
                + link + "\n\n"
                + "The link works once and expires in 30 minutes. If you did not ask for it, ignore this email: "
                + "your password stays as it is.\n";
    }

    static String html(String fullName, String link) {
        String name = HtmlUtils.htmlEscape(fullName);
        String href = HtmlUtils.htmlEscape(link);
        return "<div style=\"font-family:Segoe UI,Arial,sans-serif;color:#101828;max-width:32rem\">"
                + "<p>Hello " + name + ",</p>"
                + "<p>Someone asked to reset your SmartMart password. Choose a new one here:</p>"
                + "<p><a href=\"" + href + "\" style=\"display:inline-block;padding:10px 18px;border-radius:8px;"
                + "background:#1f6e85;color:#ffffff;text-decoration:none;font-weight:600\">Choose a new password</a></p>"
                + "<p style=\"color:#4b5563\">The link works once and expires in 30 minutes. If you did not ask for it, "
                + "ignore this email: your password stays as it is.</p></div>";
    }
}
