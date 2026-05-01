package com.lostfound.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ResetPasswordRequest(
    @NotBlank @Email String email,
    @NotBlank @Pattern(regexp = "\\d{6}", message = "Code must be 6 digits.") String code,
    @NotBlank @Size(min = 6, max = 100, message = "Password must be 6–100 characters.") String newPassword
) {}
