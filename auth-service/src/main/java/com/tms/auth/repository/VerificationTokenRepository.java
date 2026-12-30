package com.tms.auth.repository;

import com.tms.auth.entity.VerificationToken;
import com.tms.auth.enums.TokenType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface VerificationTokenRepository extends JpaRepository<VerificationToken, Long> {

    Optional<VerificationToken> findTopByUserIdAndTokenTypeAndConsumedFalseOrderByCreatedAtDesc(
            Long userId,
            TokenType tokenType
    );

    Optional<VerificationToken> findByTokenHashAndTokenTypeAndConsumedFalse(
            String tokenHash,
            TokenType tokenType
    );
}
