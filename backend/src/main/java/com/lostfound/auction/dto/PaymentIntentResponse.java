package com.lostfound.auction.dto;

import java.math.BigDecimal;

public record PaymentIntentResponse(
    String clientSecret,
    String paymentIntentId,
    BigDecimal amountUsd,
    BigDecimal amountPkr,
    String publishableKey
) {}
