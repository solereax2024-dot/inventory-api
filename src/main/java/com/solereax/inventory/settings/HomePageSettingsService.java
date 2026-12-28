package com.solereax.inventory.settings;

import com.solereax.inventory.inventory.Product;
import com.solereax.inventory.inventory.ProductRepository;
import java.net.URI;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class HomePageSettingsService {
    private static final Short SETTINGS_ID = 1;
    private static final int MAX_SELECTED_PRODUCTS = 12;

    private final HomePageSettingsRepository settingsRepository;
    private final ProductRepository productRepository;

    public HomePageSettingsService(HomePageSettingsRepository settingsRepository, ProductRepository productRepository) {
        this.settingsRepository = settingsRepository;
        this.productRepository = productRepository;
    }

    @Transactional(readOnly = true)
    public HomePageSettingsResponse getSettings() {
        return toResponse(settingsRepository.findById(SETTINGS_ID).orElseGet(HomePageSettings::new));
    }

    @Transactional
    public HomePageSettingsResponse saveSettings(HomePageSettingsRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Homepage settings are required.");
        }

        HomePageSettings settings = settingsRepository.findById(SETTINGS_ID).orElseGet(HomePageSettings::new);
        settings.setId(SETTINGS_ID);
        settings.setHeroTitle(trimToEmpty(request.heroTitle()));
        settings.setHeroSubtitle(trimToEmpty(request.heroSubtitle()));
        List<String> imageUrls = normalizeImageUrls(request.heroImageUrls() == null
                ? List.of(trimToEmpty(request.heroImageUrl())) : request.heroImageUrls());
        settings.setHeroImageUrls(String.join("\n", imageUrls));
        settings.setHeroImageUrl(imageUrls.isEmpty() ? "" : imageUrls.get(0));
        settings.setHeroButtonLabel(trimToEmpty(request.heroButtonLabel()));
        settings.setHeroButtonUrl(normalizeButtonUrl(request.heroButtonUrl()));
        settings.setHeroVisible(request.heroVisible());
        settings.setNewArrivalsTitle(defaultIfBlank(request.newArrivalsTitle(), "New Arrivals"));
        settings.setNewArrivalProductIds(serializeProductIds(request.newArrivalProductIds()));
        settings.setNewArrivalsVisible(request.newArrivalsVisible());
        settings.setFeaturedTitle(defaultIfBlank(request.featuredTitle(), "Featured Picks"));
        settings.setFeaturedProductIds(serializeProductIds(request.featuredProductIds()));
        settings.setFeaturedVisible(request.featuredVisible());
        settings.setUpdatedAt(Instant.now());

        return toResponse(settingsRepository.save(settings));
    }

    private String serializeProductIds(List<Long> requestedIds) {
        List<Long> ids = normalizeIds(requestedIds);
        if (ids.isEmpty()) {
            return "";
        }

        Map<Long, Product> productsById = productRepository.findAllById(ids).stream()
                .filter(Product::isActive)
                .collect(Collectors.toMap(Product::getId, Function.identity()));
        if (productsById.size() != ids.size()) {
            throw new IllegalArgumentException("Selected homepage products must exist and be active.");
        }
        return ids.stream().map(String::valueOf).collect(Collectors.joining(","));
    }

    private List<Long> normalizeIds(List<Long> requestedIds) {
        if (requestedIds == null || requestedIds.isEmpty()) {
            return List.of();
        }
        if (requestedIds.size() > MAX_SELECTED_PRODUCTS) {
            throw new IllegalArgumentException("Choose no more than 12 products per homepage section.");
        }
        Set<Long> uniqueIds = new LinkedHashSet<>();
        for (Long id : requestedIds) {
            if (id == null || id < 1) {
                throw new IllegalArgumentException("Homepage product IDs must be positive.");
            }
            uniqueIds.add(id);
        }
        return new ArrayList<>(uniqueIds);
    }

    private HomePageSettingsResponse toResponse(HomePageSettings settings) {
        return new HomePageSettingsResponse(
                settings.getHeroTitle(),
                settings.getHeroSubtitle(),
                settings.getHeroImageUrl(),
                settings.getHeroButtonLabel(),
                settings.getHeroButtonUrl(),
                settings.isHeroVisible(),
                settings.getNewArrivalsTitle(),
                parseProductIds(settings.getNewArrivalProductIds()),
                settings.isNewArrivalsVisible(),
                settings.getFeaturedTitle(),
                parseProductIds(settings.getFeaturedProductIds()),
                settings.isFeaturedVisible(),
                settings.getUpdatedAt(),
                parseImageUrls(settings)
        );
    }

    private List<String> normalizeImageUrls(List<String> urls) {
        if (urls.size() > 10) {
            throw new IllegalArgumentException("Choose no more than 10 homepage images.");
        }
        List<String> result = new ArrayList<>();
        for (String value : urls) {
            String url = trimToEmpty(value);
            if (url.isEmpty()) continue;
            if (url.length() > 500 || url.contains("\n") || url.contains("\r")) {
                throw new IllegalArgumentException("Invalid homepage image URL.");
            }
            result.add(url);
        }
        return result;
    }

    private List<String> parseImageUrls(HomePageSettings settings) {
        String urls = settings.getHeroImageUrls();
        if (urls == null || urls.isBlank()) {
            String legacy = trimToEmpty(settings.getHeroImageUrl());
            return legacy.isEmpty() ? List.of() : List.of(legacy);
        }
        return urls.lines().filter(line -> !line.isBlank()).toList();
    }

    private List<Long> parseProductIds(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        List<Long> ids = new ArrayList<>();
        for (String part : value.split(",")) {
            try {
                long id = Long.parseLong(part.trim());
                if (id > 0) {
                    ids.add(id);
                }
            } catch (NumberFormatException ignored) {
                // Skip malformed legacy values rather than breaking the public homepage.
            }
        }
        return ids;
    }

    private String normalizeButtonUrl(String value) {
        String url = defaultIfBlank(value, "/collections");
        if (url.startsWith("/") && !url.startsWith("//")) {
            return url;
        }
        try {
            URI uri = URI.create(url);
            String scheme = uri.getScheme();
            if (uri.isAbsolute() && ("https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme))) {
                return uri.toASCIIString();
            }
        } catch (IllegalArgumentException ignored) {
            // Report the same validation message for malformed and unsupported URLs.
        }
        throw new IllegalArgumentException("Homepage button links must use a site path or http(s) URL.");
    }

    private String defaultIfBlank(String value, String fallback) {
        String trimmed = trimToEmpty(value);
        return trimmed.isBlank() ? fallback : trimmed;
    }

    private String trimToEmpty(String value) {
        return value == null ? "" : value.trim();
    }
}
