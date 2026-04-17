package com.lostfound.barter.dto;

import com.lostfound.lostfound.ItemCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record BarterOfferSubmitRequest(
    @NotBlank @Size(max = 200) String offerTitle,
    @NotNull ItemCategory offerCategory,
    @NotBlank @Size(max = 4000) String offerDescription
) {}
