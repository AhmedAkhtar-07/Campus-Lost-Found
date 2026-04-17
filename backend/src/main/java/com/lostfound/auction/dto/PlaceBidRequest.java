package com.lostfound.auction.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record PlaceBidRequest(
    @NotNull @DecimalMin("1.00") BigDecimal amount
) {}
