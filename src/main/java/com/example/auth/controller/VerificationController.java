package com.example.auth.controller;

import com.example.auth.entity.User;
import com.example.auth.service.AuthService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/verify")
public class VerificationController {

    private final AuthService authService;

    public VerificationController(AuthService authService) {
        this.authService = authService;
    }


     // GET /api/verify?token=...

    @GetMapping
    public ResponseEntity<?> verify(@RequestParam("token") String token) {
        try {
            User u = authService.verifyToken(token);
            return ResponseEntity.ok("Email verified successfully for " + u.getEmail());
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(ex.getMessage());
        }
    }
}
