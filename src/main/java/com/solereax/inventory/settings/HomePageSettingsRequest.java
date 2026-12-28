package com.solereax.inventory.settings;

import jakarta.validation.constraints.Size;
import java.util.List;

public record HomePageSettingsRequest(
        @Size(max = 180) String heroTitle,
        @Size(max = 500) String heroSubtitle,
        @Size(max = 500) String heroImageUrl,
        @Size(max = 80) String heroButtonLabel,
        @Size(max = 300) String heroButtonUrl,
        boolean heroVisible,
        @Size(max = 120) String newArrivalsTitle,
        @Size(max = 12) List<Long> newArrivalProductIds,
        boolean newArrivalsVisible,
        @Size(max = 120) String featuredTitle,
        @Size(max = 12) List<Long> featuredProductIds,
        boolean featuredVisible,
        @Size(max = 10) List<@Size(max = 500) String> heroImageUrls,
        @Size(max = 12) List<@jakarta.validation.Valid HomePageProductSelection> newArrivalSelections,
        @Size(max = 10) List<@Size(max = 500) String> mobileHeroImageUrls
) {
}
