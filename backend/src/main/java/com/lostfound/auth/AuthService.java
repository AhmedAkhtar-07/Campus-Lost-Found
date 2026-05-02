package com.lostfound.auth;

import com.lostfound.auth.dto.AuthResponse;
import com.lostfound.auth.dto.LoginRequest;
import com.lostfound.auth.dto.RegisterRequest;
import com.lostfound.auth.dto.UpdateProfileRequest;
import com.lostfound.auth.dto.UserResponse;
import com.lostfound.common.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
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

    public AuthService(
        UserRepository userRepository,
        PasswordEncoder passwordEncoder,
        JwtService jwtService,
        AuthenticationManager authenticationManager
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.authenticationManager = authenticationManager;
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
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS,
                "Too many failed attempts. Try again in " + Math.max(1, secondsLeft) + " seconds.");
        }

        try {
            authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(email, request.password())
            );
        } catch (LockedException | DisabledException e) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Account is blocked. Contact support.");
        } catch (BadCredentialsException e) {
            recordFailure(email);
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password.");
        }

        // Successful login → clear any prior failure counter for this email.
        attempts.remove(email);

        User user = userRepository.findByEmail(email)
            .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password."));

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

    public UserResponse updateProfile(User user, UpdateProfileRequest request) {
        user.setName(request.name().trim());
        userRepository.save(user);
        return UserResponse.from(user);
    }
}
