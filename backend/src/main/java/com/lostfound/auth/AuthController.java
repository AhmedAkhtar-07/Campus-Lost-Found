package com.lostfound.auth;

import com.lostfound.auth.dto.AuthResponse;
import com.lostfound.auth.dto.LoginRequest;
import com.lostfound.auth.dto.RegisterRequest;
import com.lostfound.auth.dto.UpdateProfileRequest;
import com.lostfound.auth.dto.UserResponse;
import com.lostfound.common.ApiException;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    // UC-01a: Register
    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.ok(authService.register(request));
    }

    // UC-01b: Login
    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    // UC-01-ext: Sign in with Google. Body: { "idToken": "<google-id-token>" }
    @PostMapping("/google")
    public ResponseEntity<AuthResponse> google(@RequestBody Map<String, String> body) {
        String idToken = body == null ? null : body.get("idToken");
        return ResponseEntity.ok(authService.googleLogin(idToken));
    }

    // UC-01c: Logout — stateless JWT, client discards token; endpoint exists for auditability
    @PostMapping("/logout")
    public ResponseEntity<Map<String, String>> logout() {
        return ResponseEntity.ok(Map.of("status", "logged_out"));
    }

    // Fetch current user (used by frontend on app boot to restore session)
    @GetMapping("/me")
    public ResponseEntity<UserResponse> me(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof AppUserDetails details)) {
            throw new ApiException(org.springframework.http.HttpStatus.UNAUTHORIZED, "Not authenticated.");
        }
        return ResponseEntity.ok(UserResponse.from(details.getUser()));
    }

    // Update current user's profile (display name)
    @PatchMapping("/me")
    public ResponseEntity<UserResponse> updateMe(
        Authentication authentication,
        @Valid @RequestBody UpdateProfileRequest request
    ) {
        if (authentication == null || !(authentication.getPrincipal() instanceof AppUserDetails details)) {
            throw new ApiException(org.springframework.http.HttpStatus.UNAUTHORIZED, "Not authenticated.");
        }
        return ResponseEntity.ok(authService.updateProfile(details.getUser(), request));
    }
}
