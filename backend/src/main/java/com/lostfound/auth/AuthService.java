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

@Service
public class AuthService {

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
        try {
            authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.email().toLowerCase().trim(), request.password())
            );
        } catch (LockedException | DisabledException e) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Account is blocked. Contact support.");
        } catch (BadCredentialsException e) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password.");
        }

        User user = userRepository.findByEmail(request.email().toLowerCase().trim())
            .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password."));

        String token = jwtService.generate(user);
        return new AuthResponse(token, jwtService.getExpirationMs(), UserResponse.from(user));
    }

    public UserResponse updateProfile(User user, UpdateProfileRequest request) {
        user.setName(request.name().trim());
        userRepository.save(user);
        return UserResponse.from(user);
    }
}
