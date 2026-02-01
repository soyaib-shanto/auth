package com.example.auth.service;

import com.example.auth.entity.User;
import com.example.auth.entity.VerificationToken;
import com.example.auth.repository.VerificationTokenRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import jakarta.transaction.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;

@Service
public class VerificationTokenService {

    private final VerificationTokenRepository tokenRepository;
    private final long expiryMinutes;

    public VerificationTokenService(VerificationTokenRepository tokenRepository,
                                    @Value("${app.verification.expiry-minutes}") long expiryMinutes) {
        this.tokenRepository = tokenRepository;
        this.expiryMinutes = expiryMinutes;
    }

    @Transactional
    public VerificationToken createTokenForUser(User user) {
        // delete existing tokens for user (invalidate old ones)
        tokenRepository.deleteByUser(user);

        String tokenStr = UUID.randomUUID().toString();
        Instant now = Instant.now();
        Instant expiresAt = now.plus(expiryMinutes, ChronoUnit.MINUTES);
        VerificationToken token = new VerificationToken(tokenStr, user, expiresAt, now);
        return tokenRepository.save(token);
    }

    public Optional<VerificationToken> findByToken(String token) {
        return tokenRepository.findByToken(token);
    }

    @Transactional
    public void removeTokenForUser(User user) {
        tokenRepository.deleteByUser(user);
    }
}
