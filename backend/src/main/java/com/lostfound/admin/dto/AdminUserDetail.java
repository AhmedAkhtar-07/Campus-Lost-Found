package com.lostfound.admin.dto;

import com.lostfound.auth.AccountStatus;
import com.lostfound.auth.UserRole;

import java.time.Instant;

/** UC-20 step 6: details an admin sees when opening a specific user's profile. */
public record AdminUserDetail(
    Long id,
    String name,
    String email,
    UserRole role,
    AccountStatus accountStatus,
    Instant joinDate,
    long reportsCreated,
    long bartersPosted,
    long auctionsStarted,
    long bidsPlaced,
    long claimsSubmitted,
    long flagsAgainstUser   // notifications of "your post was removed by admin" sent to this user
) {}
