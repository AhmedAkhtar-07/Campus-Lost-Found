package com.lostfound.lostfound.dto;

import com.lostfound.lostfound.ReportStatus;
import jakarta.validation.constraints.NotNull;

public record StatusUpdateRequest(@NotNull ReportStatus status) {}
