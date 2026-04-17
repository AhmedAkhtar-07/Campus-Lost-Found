package com.lostfound.auction.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record StartAuctionRequest(
    @NotNull @DecimalMin("140.00") @DecimalMax("100000.00") BigDecimal startingPrice,
    @NotNull @DecimalMin("1.00") @DecimalMax("10000.00") BigDecimal minimumBidIncrement,
    @NotNull @Min(1) @Max(7) Integer durationDays
) {}
