package com.lostfound.claim.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record ClaimSubmitRequest(
    @NotEmpty List<@NotBlank @Size(max = 1000) String> answers
) {}
