package com.smartmart.auth.service;

import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Picks the {@link PasswordResetMailer}: Brevo's HTTPS API when a key is set,
 * otherwise the log. HTTPS rather than SMTP because Render's free plan blocks
 * outbound SMTP ports (docs/decisions.md).
 */
@Configuration
class MailConfig {

    private static final Logger log = LoggerFactory.getLogger(MailConfig.class);

    @Bean
    PasswordResetMailer passwordResetMailer(MailSettings settings, RestClient.Builder builder) {
        if (!settings.sendsRealEmail()) {
            log.warn("BREVO_API_KEY is not set: password reset links are written to the log, not emailed");
            return new LoggingPasswordResetMailer();
        }
        if (settings.from() == null || settings.from().isBlank()) {
            throw new IllegalStateException("BREVO_API_KEY is set but MAIL_FROM is empty: set the verified sender address");
        }
        SimpleClientHttpRequestFactory timeouts = new SimpleClientHttpRequestFactory();
        timeouts.setConnectTimeout(Duration.ofSeconds(5));
        timeouts.setReadTimeout(Duration.ofSeconds(10));
        RestClient client = builder.baseUrl("https://api.brevo.com/v3").requestFactory(timeouts).build();
        return new BrevoPasswordResetMailer(client, settings);
    }
}
