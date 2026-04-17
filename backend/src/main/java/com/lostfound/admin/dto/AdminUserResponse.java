package com.lostfound.admin.dto;

import com.lostfound.auth.AccountStatus;
import com.lostfound.auth.User;
import com.lostfound.auth.UserRole;

import java.time.Instant;

public record AdminUserResponse(
    Long id,
    String name,
    String email,
    UserRole role,
    AccountStatus accountStatus,
    Instant joinDate,
    long reportCount
) {
    public static AdminUserResponse from(User u, long reportCount) {
        return new AdminUserResponse(
            u.getId(), u.getName(), u.getEmail(), u.getRole(),
            u.getAccountStatus(), u.getJoinDate(), reportCount
        );
    }
}
