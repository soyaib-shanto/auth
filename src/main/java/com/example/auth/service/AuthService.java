package com.example.auth.service;

import com.example.auth.entity.User;
import com.example.auth.entity.VerificationToken;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import jakarta.transaction.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

@Service
public class AuthService {

    private final UserService userService;
    private final VerificationTokenService tokenService;
    private final EmailService emailService;
    private final String baseUrl;
    private final long resendCooldownMinutes;

    public AuthService(UserService userService,
                       VerificationTokenService tokenService,
                       EmailService emailService,
                       @Value("${app.base-url}") String baseUrl,
                       @Value("${app.verification.resend-cooldown-minutes}") long resendCooldownMinutes) {
        this.userService = userService;
        this.tokenService = tokenService;
        this.emailService = emailService;
        this.baseUrl = baseUrl;
        this.resendCooldownMinutes = resendCooldownMinutes;
    }

   
      //Sends verification email to the user. Enforces the resend cooldown rule.
      //If cooldown not elapsed, throws IllegalStateException with a clear message.
  
    @Transactional
    public VerificationToken sendVerificationEmail(User user) {
        Instant now = Instant.now();
        if (user.getLastVerificationEmailSentAt() != null) {
            Instant allowedAt = user.getLastVerificationEmailSentAt().plus(resendCooldownMinutes, ChronoUnit.MINUTES);
            if (now.isBefore(allowedAt)) {
                long secondsLeft = allowedAt.getEpochSecond() - now.getEpochSecond();
                throw new IllegalStateException("Verification email already sent recently. Try again in " + secondsLeft + " seconds.");
            }
        }

        // Create (and thus invalidate previous tokens)
        VerificationToken token = tokenService.createTokenForUser(user);

        // mark last sent on user
        user.setLastVerificationEmailSentAt(now);
        userService.save(user);

        // Build verification URL
        String verifyLink = buildVerificationLink(token.getToken());

        String html = "<p>Hello " + user.getFullName() + ",</p>"
                + "<p>Please verify your email by clicking the link below. The link expires in " + tokenExpiryMinutes() + " minutes.</p>"
                + "<p><a href=\"" + verifyLink + "\">Verify Email</a></p>"
                + "<p>If you did not register, you can ignore this email.</p>";

        emailService.sendHtmlMessage(user.getEmail(), "Verify your email", html);
        return token;
    }

    private long tokenExpiryMinutes() {
        // Read from VerificationTokenService via field? We don't keep dynamic config here; the email message uses token expiry minutes from service config.
        // For simplicity, compute the expiry as the difference between createdAt and expiresAt for last token if needed elsewhere.
        return 10L;
    }

    private String buildVerificationLink(String token) {
        if (baseUrl.endsWith("/")) {
            return baseUrl + "api/verify?token=" + token;
        } else {
            return baseUrl + "/api/verify?token=" + token;
        }
    }

  
      //Validates verification token and verifies the user if token valid.
      //Returns the verified user.

    @Transactional
    public User verifyToken(String tokenStr) {
        Optional<VerificationToken> maybe = tokenService.findByToken(tokenStr);
        if (maybe.isEmpty()) {
            throw new IllegalArgumentException("Invalid or already used verification link.");
        }
        VerificationToken token = maybe.get();
        if (token.getExpiresAt().isBefore(Instant.now())) {
            // remove expired token to clean up
            tokenService.removeTokenForUser(token.getUser());
            throw new IllegalArgumentException("Verification link has expired.");
        }

        User u = token.getUser();
        u.setVerified(true);
        userService.save(u);

        // remove token after successful verification
        tokenService.removeTokenForUser(u);

        return u;
    }
}
