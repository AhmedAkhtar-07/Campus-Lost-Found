package com.lostfound.lostfound.dto;

import com.lostfound.lostfound.ContactPreference;
import com.lostfound.lostfound.ItemCategory;
import com.lostfound.lostfound.ReportType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

public record ReportRequest(
    @NotNull ReportType type,
    @NotBlank @Size(max = 200) String title,
    @NotNull ItemCategory category,
    @NotBlank @Size(max = 1000) String description,
    @NotBlank @Size(max = 200) String location,
    @NotNull @PastOrPresent LocalDateTime itemDate,
    @NotNull ContactPreference contactPreference,
    @Size(max = 30) String contactPhone,
    List<@NotBlank @Size(max = 500) String> verificationQuestions,
    /** Only meaningful on FOUND creation from the 'I have this' CTA — ID of the LOST report being responded to. */
    Long respondsToReportId
) {}
