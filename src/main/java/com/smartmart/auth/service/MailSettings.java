package com.smartmart.auth.service;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * How password reset emails are sent, from {@code smartmart.mail} in
 * application.yml (FR-AUTH-9). The API key is a secret: it comes only from
 * the {@code BREVO_API_KEY} environment variable.
 *
 * @param appUrl      the address users open SmartMart at, such as
 *                    https://smartmart.onrender.com; reset links start with it.
 *                    It is set, not taken from the request, so a forged Host
 *                    header cannot point a link at another site.
 * @param brevoApiKey Brevo transactional email key; blank writes links to the log instead
 * @param from        sender address, verified in Brevo
 * @param fromName    sender name shown in the inbox
 */
@ConfigurationProperties("smartmart.mail")
public record MailSettings(String appUrl, String brevoApiKey, String from, String fromName) {

    boolean sendsRealEmail() {
        return brevoApiKey != null && !brevoApiKey.isBlank();
    }
}
