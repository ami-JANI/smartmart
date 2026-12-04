package com.smartmart.auth.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.smartmart.auth.domain.PasswordResetToken;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Long> {

    Optional<PasswordResetToken> findByTokenHash(String tokenHash);

    /** Links already sent to a user that are still waiting to be used. */
    List<PasswordResetToken> findByUser_IdAndUsedAtIsNull(Long userId);

    boolean existsByUser_IdAndCreatedAtAfter(Long userId, Instant since);
}
