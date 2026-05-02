package com.lostfound.barter.dto;

import com.lostfound.lostfound.ContactPreference;
import com.lostfound.lostfound.ItemCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record BarterListingRequest(
    @NotBlank @Size(max = 200) String title,
    @NotNull ItemCategory category,
    @NotBlank @Size(max = 1000) String description,
    @Size(max = 200) String location,
    @Size(max = 60) String itemCondition,
    @NotNull ItemCategory wantsCategory,
    @NotBlank @Size(max = 1000) String wantsDescription,
    @NotNull ContactPreference contactPreference,
    @Size(max = 30) String contactPhone
) {}
