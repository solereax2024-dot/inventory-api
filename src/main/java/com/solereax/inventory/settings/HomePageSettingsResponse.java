package com.solereax.inventory.settings;

import java.time.Instant;
import java.util.List;

public record HomePageSettingsResponse(
        String heroTitle,
        String heroSubtitle,
        String heroImageUrl,
        String heroButtonLabel,
        String heroButtonUrl,
        boolean heroVisible,
        String newArrivalsTitle,
        List<Long> newArrivalProductIds,
        boolean newArrivalsVisible,
        String featuredTitle,
        List<Long> featuredProductIds,
        boolean featuredVisible,
        Instant updatedAt,
        List<String> heroImageUrls,
        List<HomePageProductSelection> newArrivalSelections,
        List<String> mobileHeroImageUrls
) {
}
