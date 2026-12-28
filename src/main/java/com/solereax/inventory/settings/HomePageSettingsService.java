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
import java.util.Locale;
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
        if (request.mobileHeroImageUrls() != null) {
            settings.setMobileHeroImageUrls(String.join("\n", normalizeImageUrls(request.mobileHeroImageUrls())));
        }
        settings.setHeroButtonLabel(trimToEmpty(request.heroButtonLabel()));
        settings.setHeroButtonUrl(normalizeButtonUrl(request.heroButtonUrl()));
        settings.setHeroVisible(request.heroVisible());
        settings.setNewArrivalsTitle(defaultIfBlank(request.newArrivalsTitle(), "New Arrivals"));
        List<HomePageProductSelection> selections = normalizeSelections(request.newArrivalSelections(), request.newArrivalProductIds());
        settings.setNewArrivalProductSelections(serializeSelections(selections));
        settings.setNewArrivalProductIds(selections.stream().map(HomePageProductSelection::productId).distinct()
                .map(String::valueOf).collect(Collectors.joining(",")));
        settings.setNewArrivalsVisible(request.newArrivalsVisible());
        settings.setFeaturedTitle(defaultIfBlank(request.featuredTitle(), "Featured Picks"));
        settings.setFeaturedProductIds(serializeProductIds(request.featuredProductIds()));
        settings.setFeaturedVisible(request.featuredVisible());
        settings.setUpdatedAt(Instant.now());

        return toResponse(settingsRepository.save(settings));
    }

    private List<HomePageProductSelection> normalizeSelections(
            List<HomePageProductSelection> requestedSelections,
            List<Long> legacyProductIds
    ) {
        if (requestedSelections == null) {
            List<Long> legacyIds = normalizeIds(legacyProductIds);
            if (legacyIds.isEmpty()) return List.of();
            Map<Long, Product> legacyProducts = productRepository.findAllById(legacyIds).stream()
                    .filter(Product::isActive)
                    .collect(Collectors.toMap(Product::getId, Function.identity()));
            if (legacyProducts.size() != legacyIds.size()) {
                throw new IllegalArgumentException("Selected homepage products must exist and be active.");
            }
            return legacyIds.stream().map(id -> new HomePageProductSelection(id, resolvePrimaryColorway(legacyProducts.get(id)))).toList();
        }
        if (requestedSelections.size() > MAX_SELECTED_PRODUCTS) {
            throw new IllegalArgumentException("Choose no more than 12 colorways per homepage section.");
        }

        Map<Long, Product> productsById = productRepository.findAllById(requestedSelections.stream()
                        .filter(selection -> selection != null)
                        .map(HomePageProductSelection::productId).filter(id -> id != null && id > 0).distinct().toList()).stream()
                .filter(Product::isActive)
                .collect(Collectors.toMap(Product::getId, Function.identity()));
        Set<String> seen = new LinkedHashSet<>();
        List<HomePageProductSelection> normalized = new ArrayList<>();
        for (HomePageProductSelection selection : requestedSelections) {
            if (selection == null || selection.productId() == null || selection.productId() < 1) {
                throw new IllegalArgumentException("Homepage product IDs must be positive.");
            }
            Product product = productsById.get(selection.productId());
            if (product == null) {
                throw new IllegalArgumentException("Selected homepage products must exist and be active.");
            }
            String colorway = normalizeColorway(selection.colorway());
            if (colorway.isBlank() || colorway.contains("|") || colorway.contains("\n") || colorway.contains("\r")
                    || !availableColorways(product).contains(colorway)) {
                throw new IllegalArgumentException("Selected homepage colorways must belong to their product.");
            }
            if (seen.add(selection.productId() + "|" + colorway)) {
                normalized.add(new HomePageProductSelection(selection.productId(), colorway));
            }
        }
        return normalized;
    }

    private String serializeProductIds(List<Long> requestedIds) {
        List<Long> ids = normalizeIds(requestedIds);
        if (ids.isEmpty()) return "";
        Map<Long, Product> productsById = productRepository.findAllById(ids).stream()
                .filter(Product::isActive)
                .collect(Collectors.toMap(Product::getId, Function.identity()));
        if (productsById.size() != ids.size()) {
            throw new IllegalArgumentException("Selected homepage products must exist and be active.");
        }
        return ids.stream().map(String::valueOf).collect(Collectors.joining(","));
    }

    private Set<String> availableColorways(Product product) {
        Set<String> colorways = new LinkedHashSet<>();
        product.getStocks().forEach(stock -> addColorway(colorways, stock.getColorway()));
        product.getColorwayImages().forEach(image -> addColorway(colorways, image.getColorway()));
        product.getColorwayDetails().forEach(details -> addColorway(colorways, details.getColorway()));
        String mainColor = normalizeColorway(product.getMainColor());
        if (!mainColor.isBlank()) colorways.add(mainColor);
        if (colorways.isEmpty()) colorways.add("DEFAULT");
        if (colorways.size() > 1) colorways.remove("DEFAULT");
        return colorways;
    }

    private void addColorway(Set<String> colorways, String value) {
        String normalized = normalizeColorway(value);
        if (!normalized.isBlank()) colorways.add(normalized);
    }

    private String resolvePrimaryColorway(Product product) {
        String mainColor = normalizeColorway(product.getMainColor());
        if (!mainColor.isBlank()) return mainColor;
        String imageColorway = product.getColorwayImages().stream()
                .map(image -> normalizeColorway(image.getColorway()))
                .filter(colorway -> !colorway.isBlank())
                .findFirst().orElse("");
        if (!imageColorway.isBlank()) return imageColorway;
        return availableColorways(product).stream().findFirst().orElse("DEFAULT");
    }

    private String serializeSelections(List<HomePageProductSelection> selections) {
        return selections.stream().map(selection -> selection.productId() + "|" + selection.colorway())
                .collect(Collectors.joining("\n"));
    }

    private List<HomePageProductSelection> parseSelections(String value) {
        if (value == null || value.isBlank()) return List.of();
        List<HomePageProductSelection> selections = new ArrayList<>();
        for (String line : value.lines().toList()) {
            String[] parts = line.split("\\|", 2);
            if (parts.length != 2) continue;
            try {
                long id = Long.parseLong(parts[0]);
                String colorway = normalizeColorway(parts[1]);
                if (id > 0 && !colorway.isBlank()) selections.add(new HomePageProductSelection(id, colorway));
            } catch (NumberFormatException ignored) {
                // Skip malformed stored values rather than breaking homepage settings.
            }
        }
        return selections;
    }

    private String normalizeColorway(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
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
        List<HomePageProductSelection> selections = parseSelections(settings.getNewArrivalProductSelections());
        if (selections.isEmpty()) {
            List<Long> legacyIds = parseProductIds(settings.getNewArrivalProductIds());
            if (!legacyIds.isEmpty()) {
                Map<Long, Product> productsById = productRepository.findAllById(legacyIds).stream()
                        .filter(Product::isActive)
                        .collect(Collectors.toMap(Product::getId, Function.identity()));
                selections = legacyIds.stream().filter(productsById::containsKey)
                        .map(id -> new HomePageProductSelection(id, resolvePrimaryColorway(productsById.get(id)))).toList();
            }
        }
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
                parseImageUrls(settings),
                selections,
                parseMobileImageUrls(settings)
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

    private List<String> parseMobileImageUrls(HomePageSettings settings) {
        String urls = settings.getMobileHeroImageUrls();
        return urls == null || urls.isBlank() ? List.of() : urls.lines().filter(line -> !line.isBlank()).toList();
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
