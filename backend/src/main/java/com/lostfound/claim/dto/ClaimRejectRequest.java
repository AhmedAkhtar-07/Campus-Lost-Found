package com.lostfound.claim.dto;

import com.lostfound.claim.RejectReason;
import jakarta.validation.constraints.NotNull;

public record ClaimRejectRequest(@NotNull RejectReason reason) {}
