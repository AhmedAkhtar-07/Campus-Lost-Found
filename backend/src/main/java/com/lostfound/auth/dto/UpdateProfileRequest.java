package com.lostfound.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(
    @NotBlank @Size(min = 2, max = 120)
    @Pattern(
        regexp = "^[A-Za-z][A-Za-z0-9 '.\\-]*$",
        message = "Name must start with a letter and contain only letters, spaces, apostrophes, dots and hyphens."
    )
    String name
) {}
