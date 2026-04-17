package com.lostfound.auth.dto;

import com.lostfound.auth.AccountStatus;
import com.lostfound.auth.User;
import com.lostfound.auth.UserRole;

public record UserResponse(
    Long id,
    String name,
    String email,
    UserRole role,
    AccountStatus accountStatus
) {
    public static UserResponse from(User user) {
        return new UserResponse(
            user.getId(),
            user.getName(),
            user.getEmail(),
            user.getRole(),
            user.getAccountStatus()
        );
    }
}
