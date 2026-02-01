package com.example.auth.controller;

import com.example.auth.dto.AuthResponse;
import com.example.auth.dto.LoginRequest;
import com.example.auth.dto.RegisterRequest;
import com.example.auth.entity.User;
import com.example.auth.security.JwtService;
import com.example.auth.service.AuthService;
import com.example.auth.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Optional;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserService userService;
    private final AuthService authService;
    private final JwtService jwtService;

    public AuthController(UserService userService,
                          AuthService authService,
                          JwtService jwtService) {
        this.userService = userService;
        this.authService = authService;
        this.jwtService = jwtService;
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@Valid @RequestBody RegisterRequest req) {
        // check if user exists
        Optional<User> exists = userService.findByEmail(req.getEmail());
        if (exists.isPresent()) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Email already registered.");
        }

        User user = userService.createUser(req.getFullName(), req.getEmail(), req.getPassword());
        // send verification email
        try {
            authService.sendVerificationEmail(user);
        } catch (Exception ex) {
            // if email sending fails, delete user or you may keep it unverified. Here we keep user but inform sender.
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Failed to send verification email: " + ex.getMessage());
        }

        return ResponseEntity.status(HttpStatus.CREATED)
                .body("User registered. Verification email sent to " + user.getEmail());
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest req) {
        Optional<User> maybe = userService.findByEmail(req.getEmail());
        if (maybe.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Invalid credentials.");
        }
        User user = maybe.get();
        if (!userService.checkPassword(user, req.getPassword())) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Invalid credentials.");
        }

        if (!user.isVerified()) {
            // try to send new verification link (must respect cooldown inside service)
            try {
                authService.sendVerificationEmail(user);
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body("Email not verified. A new verification link has been sent to your email if allowed. Check your inbox.");
            } catch (IllegalStateException ise) {
                // resend cooldown not finished; return explicit error
                return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                        .body("Verification email recently sent. Please wait before requesting a new link. " + ise.getMessage());
            } catch (Exception ex) {
                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                        .body("Failed to send verification email: " + ex.getMessage());
            }
        }

        // generate JWT
        String token = jwtService.generateToken(user.getId(), user.getEmail());
        return ResponseEntity.ok(new AuthResponse(token));
    }
}
