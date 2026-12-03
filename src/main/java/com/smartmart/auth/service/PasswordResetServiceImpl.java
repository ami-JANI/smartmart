package com.smartmart.auth.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.UriComponentsBuilder;

import com.smartmart.auth.domain.PasswordResetToken;
import com.smartmart.auth.domain.User;
import com.smartmart.auth.repository.PasswordResetTokenRepository;
import com.smartmart.auth.repository.UserRepository;

@Service
class PasswordResetServiceImpl implements PasswordResetService {

    static final Duration LINK_LIFETIME = Duration.ofMinutes(30);
    /** At most one email per user in this time, so the form cannot flood an inbox. */
    static final Duration RESEND_WAIT = Duration.ofMinutes(2);
    private static final int TOKEN_BYTES = 32;

    private static final Logger log = LoggerFactory.getLogger(PasswordResetServiceImpl.class);

    private final UserRepository users;
    private final PasswordResetTokenRepository tokens;
    private final PasswordEncoder passwordEncoder;
    private final PasswordResetMailer mailer;
    private final MailSettings settings;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    @Autowired
    PasswordResetServiceImpl(UserRepository users, PasswordResetTokenRepository tokens,
                             PasswordEncoder passwordEncoder, PasswordResetMailer mailer, MailSettings settings) {
        this(users, tokens, passwordEncoder, mailer, settings, Clock.systemUTC());
    }

    PasswordResetServiceImpl(UserRepository users, PasswordResetTokenRepository tokens,
                             PasswordEncoder passwordEncoder, PasswordResetMailer mailer, MailSettings settings,
                             Clock clock) {
        this.users = users;
        this.tokens = tokens;
        this.passwordEncoder = passwordEncoder;
        this.mailer = mailer;
        this.settings = settings;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void requestReset(String usernameOrEmail) {
        Instant now = clock.instant();
        Optional<User> found = findAccount(usernameOrEmail)
                .filter(user -> user.isActive() && user.getEmail() != null)
                .filter(user -> !tokens.existsByUser_IdAndCreatedAtAfter(user.getId(), now.minus(RESEND_WAIT)));
        if (found.isEmpty()) {
            return;
        }
        User user = found.get();
        String token = newToken();
        tokens.save(new PasswordResetToken(user, hash(token), now.plus(LINK_LIFETIME)));
        try {
            mailer.send(user.getEmail(), user.getFullName(), linkFor(token));
        } catch (MailNotSentException e) {
            // The page still shows the usual message; the cause is for whoever reads the log.
            log.error("Password reset email for user {} was not sent", user.getId(), e);
        }
    }

    @Override
    @Transactional
    public boolean isUsable(String token) {
        return find(token).filter(link -> link.isUsable(clock.instant())).isPresent();
    }

    @Override
    @Transactional
    public void resetPassword(String token, String newPassword) {
        Instant now = clock.instant();
        PasswordResetToken link = find(token).filter(found -> found.isUsable(now))
                .orElseThrow(ResetLinkInvalidException::new);
        PasswordRules.check(newPassword);
        User user = link.getUser();
        user.changePassword(passwordEncoder.encode(newPassword));
        tokens.findByUser_IdAndUsedAtIsNull(user.getId()).forEach(open -> open.markUsed(now));
        link.markUsed(now);
    }

    private Optional<User> findAccount(String usernameOrEmail) {
        if (usernameOrEmail == null || usernameOrEmail.isBlank()) {
            return Optional.empty();
        }
        String typed = usernameOrEmail.strip();
        if (!typed.contains("@")) {
            return users.findByUsername(typed);
        }
        return users.findByEmail(typed.toLowerCase(Locale.ROOT)).or(() -> users.findByUsername(typed));
    }

    private Optional<PasswordResetToken> find(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        return tokens.findByTokenHash(hash(token));
    }

    private String newToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String linkFor(String token) {
        return UriComponentsBuilder.fromUriString(settings.appUrl())
                .path("/reset-password")
                .queryParam("token", token)
                .build()
                .toUriString();
    }

    /** SHA-256 in hex: the stored form of a token. The token is random, so no salt is needed. */
    static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Every Java runtime has SHA-256", e);
        }
    }
}
