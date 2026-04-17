package com.lostfound.auth.dto;

public record AuthResponse(
    String accessToken,
    long expiresInMs,
    UserResponse user
) {}
