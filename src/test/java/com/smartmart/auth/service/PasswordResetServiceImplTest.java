package com.smartmart.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import com.smartmart.auth.domain.PasswordResetToken;
import com.smartmart.auth.domain.Role;
import com.smartmart.auth.domain.RoleName;
import com.smartmart.auth.domain.User;
import com.smartmart.auth.repository.PasswordResetTokenRepository;
import com.smartmart.auth.repository.UserRepository;

class PasswordResetServiceImplTest {

    private static final Instant NOW = Instant.parse("2026-12-03T08:00:00Z");

    private final UserRepository users = mock(UserRepository.class);
    private final PasswordResetTokenRepository tokens = mock(PasswordResetTokenRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final PasswordResetMailer mailer = mock(PasswordResetMailer.class);
    private final MailSettings settings = new MailSettings("https://shop.example", "", "", "SmartMart");
    private final PasswordResetServiceImpl service = new PasswordResetServiceImpl(users, tokens, encoder, mailer,
            settings, Clock.fixed(NOW, ZoneOffset.UTC));
    private User karim;

    @BeforeEach
    void storeKarim() {
        karim = new User("karim", "Karim Uddin", "old-hash", Set.of(new Role(RoleName.CASHIER)));
        ReflectionTestUtils.setField(karim, "id", 5L);
        karim.changeEmail("karim@shop.example");
        when(users.findByUsername("karim")).thenReturn(Optional.of(karim));
        when(users.findByEmail("karim@shop.example")).thenReturn(Optional.of(karim));
        when(encoder.encode(any())).thenAnswer(call -> "hash:" + call.getArgument(0));
    }

    private String sentLink() {
        ArgumentCaptor<String> link = ArgumentCaptor.forClass(String.class);
        verify(mailer).send(eq("karim@shop.example"), eq("Karim Uddin"), link.capture());
        return link.getValue();
    }

    private PasswordResetToken savedToken() {
        ArgumentCaptor<PasswordResetToken> saved = ArgumentCaptor.forClass(PasswordResetToken.class);
        verify(tokens).save(saved.capture());
        return saved.getValue();
    }

    @Test
    void requestByUsernameEmailsALinkWhoseTokenIsStoredOnlyAsAHash() {
        service.requestReset(" karim ");

        String link = sentLink();
        assertThat(link).startsWith("https://shop.example/reset-password?token=");
        String token = link.substring(link.indexOf('=') + 1);
        assertThat(token).hasSizeGreaterThanOrEqualTo(43);
        PasswordResetToken saved = savedToken();
        assertThat(saved.getTokenHash()).isEqualTo(PasswordResetServiceImpl.hash(token)).doesNotContain(token);
        assertThat(saved.getExpiresAt()).isEqualTo(NOW.plusSeconds(30 * 60));
    }

    @Test
    void requestByEmailIgnoresCase() {
        service.requestReset("Karim@Shop.Example");

        sentLink();
    }

    @Test
    void unknownBlankDeactivatedOrEmaillessAccountsGetNothingAndNoError() {
        service.requestReset("nobody");
        service.requestReset("   ");
        service.requestReset(null);
        karim.deactivate();
        service.requestReset("karim");

        User rahim = new User("rahim", "Rahim", "h", Set.of(new Role(RoleName.CASHIER)));
        when(users.findByUsername("rahim")).thenReturn(Optional.of(rahim));
        service.requestReset("rahim");

        verify(mailer, never()).send(anyString(), anyString(), anyString());
        verify(tokens, never()).save(any());
    }

    @Test
    void secondRequestWithinTwoMinutesSendsNothing() {
        when(tokens.existsByUser_IdAndCreatedAtAfter(5L, NOW.minusSeconds(120))).thenReturn(true);

        service.requestReset("karim");

        verify(mailer, never()).send(anyString(), anyString(), anyString());
    }

    @Test
    void aMailFailureIsLoggedNotShown() {
        doThrow(new MailNotSentException("down", null)).when(mailer).send(anyString(), anyString(), anyString());

        service.requestReset("karim");

        savedToken();
    }

    private PasswordResetToken link(String token, Instant expiresAt) {
        PasswordResetToken link = new PasswordResetToken(karim, PasswordResetServiceImpl.hash(token), expiresAt);
        when(tokens.findByTokenHash(PasswordResetServiceImpl.hash(token))).thenReturn(Optional.of(link));
        return link;
    }

    @Test
    void resetSetsTheNewPasswordAndSpendsEveryOpenLink() {
        PasswordResetToken link = link("abc", NOW.plusSeconds(60));
        PasswordResetToken older = new PasswordResetToken(karim, "older", NOW.plusSeconds(60));
        when(tokens.findByUser_IdAndUsedAtIsNull(5L)).thenReturn(List.of(link, older));

        service.resetPassword("abc", "new-password");

        assertThat(karim.getPasswordHash()).isEqualTo("hash:new-password");
        assertThat(link.getUsedAt()).isEqualTo(NOW);
        assertThat(older.getUsedAt()).isEqualTo(NOW);
        assertThat(service.isUsable("abc")).isFalse();
    }

    @Test
    void expiredUsedUnknownOrDeactivatedLinksAreRefused() {
        link("expired", NOW);
        link("used", NOW.plusSeconds(60)).markUsed(NOW.minusSeconds(5));
        link("fresh", NOW.plusSeconds(1));

        for (String token : new String[] {"expired", "used", "unknown", ""}) {
            assertThat(service.isUsable(token)).as(token).isFalse();
            assertThatThrownBy(() -> service.resetPassword(token, "new-password"))
                    .isInstanceOf(ResetLinkInvalidException.class);
        }
        assertThat(service.isUsable("fresh")).isTrue();
        karim.deactivate();
        assertThat(service.isUsable("fresh")).isFalse();
        assertThat(karim.getPasswordHash()).isEqualTo("old-hash");
    }

    @Test
    void resetKeepsThePasswordRulesAndLeavesTheLinkUsable() {
        PasswordResetToken link = link("abc", NOW.plusSeconds(60));

        assertThatThrownBy(() -> service.resetPassword("abc", "1234567"))
                .isInstanceOf(UserRuleException.class)
                .extracting("field").isEqualTo("password");
        assertThat(link.getUsedAt()).isNull();
        assertThat(karim.getPasswordHash()).isEqualTo("old-hash");
    }
}
