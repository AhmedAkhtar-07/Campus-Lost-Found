package com.lostfound.auth;

import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken.Payload;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.lostfound.auth.dto.AuthResponse;
import com.lostfound.auth.dto.LoginRequest;
import com.lostfound.auth.dto.RegisterRequest;
import com.lostfound.auth.dto.UpdateProfileRequest;
import com.lostfound.auth.dto.UserResponse;
import com.lostfound.common.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Collections;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class AuthService {

    // NFR-6: lock account 5 min after 5 failed attempts (per email).
    // In-memory — resets on backend restart, which is fine for a fresh-start demo.
    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final Duration LOCKOUT_WINDOW = Duration.ofMinutes(5);
    private final ConcurrentHashMap<String, AttemptState> attempts = new ConcurrentHashMap<>();

    private record AttemptState(int count, Instant lockedUntil) {}

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;
    private final LoginAuditService loginAudit;
    private final String googleClientId;

    public AuthService(
        UserRepository userRepository,
        PasswordEncoder passwordEncoder,
        JwtService jwtService,
        AuthenticationManager authenticationManager,
        LoginAuditService loginAudit,
        @Value("${app.google.client-id:}") String googleClientId
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.authenticationManager = authenticationManager;
        this.loginAudit = loginAudit;
        this.googleClientId = googleClientId;
    }

    public AuthResponse register(RegisterRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new ApiException(HttpStatus.CONFLICT, "Email already registered. Please log in instead.");
        }

        User user = new User();
        user.setName(request.name().trim());
        user.setEmail(request.email().toLowerCase().trim());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(UserRole.STUDENT);
        user.setAccountStatus(AccountStatus.ACTIVE);
        userRepository.save(user);

        String token = jwtService.generate(user);
        return new AuthResponse(token, jwtService.getExpirationMs(), UserResponse.from(user));
    }

    public AuthResponse login(LoginRequest request) {
        String email = request.email().toLowerCase().trim();

        // NFR-6: refuse if email is currently in lockout window.
        AttemptState state = attempts.get(email);
        if (state != null && state.lockedUntil() != null && state.lockedUntil().isAfter(Instant.now())) {
            long secondsLeft = Duration.between(Instant.now(), state.lockedUntil()).getSeconds();
            loginAudit.record(email, false, "lockout_active");
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS,
                "Too many failed attempts. Try again in " + Math.max(1, secondsLeft) + " seconds.");
        }

        try {
            authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(email, request.password())
            );
        } catch (LockedException | DisabledException e) {
            loginAudit.record(email, false, "blocked");
            throw new ApiException(HttpStatus.FORBIDDEN, "Account is blocked. Contact support.");
        } catch (BadCredentialsException e) {
            recordFailure(email);
            loginAudit.record(email, false, "bad_credentials");
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password.");
        }

        // Successful login → clear any prior failure counter for this email.
        attempts.remove(email);

        User user = userRepository.findByEmail(email)
            .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password."));

        loginAudit.record(email, true, "ok");
        String token = jwtService.generate(user);
        return new AuthResponse(token, jwtService.getExpirationMs(), UserResponse.from(user));
    }

    private void recordFailure(String email) {
        attempts.compute(email, (k, prev) -> {
            int newCount = (prev == null ? 0 : prev.count()) + 1;
            Instant lockedUntil = newCount >= MAX_FAILED_ATTEMPTS
                ? Instant.now().plus(LOCKOUT_WINDOW)
                : null;
            return new AttemptState(newCount, lockedUntil);
        });
    }

    /**
     * UC-01-ext: Sign in with Google.
     * Verifies the Google ID token (audience = GOOGLE_CLIENT_ID, issuer = accounts.google.com,
     * signature, expiry) and either logs the matching user in or auto-creates a STUDENT account
     * on first sign-in. Blocked accounts are rejected.
     */
    public AuthResponse googleLogin(String idTokenString) {
        if (googleClientId == null || googleClientId.isBlank()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                "Google sign-in is not configured on this server.");
        }
        if (idTokenString == null || idTokenString.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Missing Google credential.");
        }

        Payload payload;
        try {
            GoogleIdTokenVerifier verifier = new GoogleIdTokenVerifier.Builder(
                new NetHttpTransport(), GsonFactory.getDefaultInstance())
                .setAudience(Collections.singletonList(googleClientId))
                .build();
            GoogleIdToken token = verifier.verify(idTokenString);
            if (token == null) {
                throw new ApiException(HttpStatus.UNAUTHORIZED, "Google credential could not be verified.");
            }
            payload = token.getPayload();
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Google credential is invalid.");
        }

        Boolean emailVerified = payload.getEmailVerified();
        if (emailVerified == null || !emailVerified) {
            throw new ApiException(HttpStatus.UNAUTHORIZED,
                "Your Google account's email is not verified — verify it with Google first.");
        }

        String email = String.valueOf(payload.getEmail()).toLowerCase().trim();
        String name = (String) payload.get("name");
        if (name == null || name.isBlank()) {
            String given = (String) payload.get("given_name");
            String family = (String) payload.get("family_name");
            name = ((given == null ? "" : given) + " " + (family == null ? "" : family)).trim();
        }
        if (name == null || name.isBlank()) name = email.split("@")[0];

        // Find-or-create. We never store a usable password for Google-only users —
        // a random one is set so the BCrypt column is non-null (DB constraint).
        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null) {
            user = new User();
            user.setEmail(email);
            user.setName(name.length() > 120 ? name.substring(0, 120) : name);
            user.setRole(UserRole.STUDENT);
            user.setAccountStatus(AccountStatus.ACTIVE);
            user.setPasswordHash(passwordEncoder.encode(randomPlaceholderPassword()));
            user = userRepository.save(user);
        }

        if (user.getAccountStatus() != AccountStatus.ACTIVE) {
            loginAudit.record(email, false, "google_blocked");
            throw new ApiException(HttpStatus.FORBIDDEN, "Account is blocked. Contact support.");
        }

        // Successful login → clear any prior failure counter for this email (mirrors password login).
        attempts.remove(email);

        loginAudit.record(email, true, "google_ok");
        String jwt = jwtService.generate(user);
        return new AuthResponse(jwt, jwtService.getExpirationMs(), UserResponse.from(user));
    }

    private static String randomPlaceholderPassword() {
        byte[] buf = new byte[24];
        new SecureRandom().nextBytes(buf);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(buf);
    }

    public UserResponse updateProfile(User user, UpdateProfileRequest request) {
        user.setName(request.name().trim());
        userRepository.save(user);
        return UserResponse.from(user);
    }
}
