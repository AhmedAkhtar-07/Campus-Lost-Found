package com.lostfound.barter.dto;

import com.lostfound.barter.BarterRejectReason;
import jakarta.validation.constraints.NotNull;

public record BarterRejectRequest(@NotNull BarterRejectReason reason) {}
