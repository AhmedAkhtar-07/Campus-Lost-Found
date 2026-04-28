package com.lostfound.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
    @NotBlank @Size(min = 2, max = 120)
    @Pattern(
        regexp = "^[A-Za-z][A-Za-z0-9 '.\\-]*$",
        message = "Name must start with a letter and contain only letters, spaces, apostrophes, dots and hyphens."
    )
    String name,
    @NotBlank @Email @Size(max = 190)
    @Pattern(
        regexp = "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$",
        message = "Email must be a valid address with a top-level domain (e.g. user@example.com)."
    )
    String email,
    @NotBlank @Size(min = 6, max = 64) String password
) {}
