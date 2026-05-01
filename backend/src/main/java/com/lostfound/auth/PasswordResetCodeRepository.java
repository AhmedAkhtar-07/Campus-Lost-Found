package com.lostfound.auth;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PasswordResetCodeRepository extends JpaRepository<PasswordResetCode, Long> {

    /** Latest non-used code for a user — for cooldown + verify. */
    Optional<PasswordResetCode> findFirstByUser_IdAndUsedAtIsNullOrderByCreatedAtDesc(Long userId);
}
