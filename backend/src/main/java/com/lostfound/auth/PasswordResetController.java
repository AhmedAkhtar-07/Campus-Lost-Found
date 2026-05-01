package com.lostfound.auth;

import com.lostfound.auth.dto.ForgotPasswordRequest;
import com.lostfound.auth.dto.ResetPasswordRequest;
import com.lostfound.auth.dto.VerifyResetCodeRequest;
import com.lostfound.common.ApiException;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@RestController
@RequestMapping("/api/auth")
public class PasswordResetController {

    private final PasswordResetService service;

    // Light per-email rate limit: max 5 forgot-password requests per hour.
    // Cooldown between sends is enforced inside PasswordResetService.
    private static final int MAX_PER_HOUR = 5;
    private final ConcurrentHashMap<String, RateBucket> buckets = new ConcurrentHashMap<>();

    public PasswordResetController(PasswordResetService service) {
        this.service = service;
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<Map<String, String>> forgot(@Valid @RequestBody ForgotPasswordRequest req) {
        rateLimit(req.email());
        service.requestReset(req.email());
        // Generic response: don't reveal whether the email exists.
        return ResponseEntity.ok(Map.of("status",
            "If an account exists for this email, a 6-digit code has been sent."));
    }

    @PostMapping("/verify-reset-code")
    public ResponseEntity<Map<String, String>> verify(@Valid @RequestBody VerifyResetCodeRequest req) {
        service.verifyCode(req.email(), req.code());
        return ResponseEntity.ok(Map.of("status", "verified"));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<Map<String, String>> reset(@Valid @RequestBody ResetPasswordRequest req) {
        service.resetPassword(req.email(), req.code(), req.newPassword());
        return ResponseEntity.ok(Map.of("status", "password_reset"));
    }

    private void rateLimit(String email) {
        String key = email == null ? "" : email.trim().toLowerCase();
        Instant now = Instant.now();
        RateBucket b = buckets.compute(key, (k, existing) -> {
            if (existing == null || existing.windowStart.isBefore(now.minus(Duration.ofHours(1)))) {
                return new RateBucket(now, 1);
            }
            return new RateBucket(existing.windowStart, existing.count + 1);
        });
        if (b.count > MAX_PER_HOUR) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS,
                "Too many reset requests for this email. Try again later.");
        }
    }

    private record RateBucket(Instant windowStart, int count) {}
}
