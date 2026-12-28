package com.solereax.inventory.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.solereax.inventory.inventory.ProductRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class HomePageSettingsServiceTest {
    @Test
    void savesHomepageTextAndProductOrder() {
        HomePageSettingsRepository settingsRepository = mock(HomePageSettingsRepository.class);
        ProductRepository productRepository = mock(ProductRepository.class);
        when(settingsRepository.findById((short) 1)).thenReturn(Optional.empty());
        when(settingsRepository.save(any(HomePageSettings.class))).thenAnswer(invocation -> invocation.getArgument(0));
        HomePageSettingsService service = new HomePageSettingsService(settingsRepository, productRepository);

        HomePageSettingsResponse saved = service.saveSettings(new HomePageSettingsRequest(
                "Fresh finds", "This season's picks", "/uploads/homepage/hero.webp", "Explore", "/collections",
                true, "New Arrivals", List.of(), true, "Featured Picks", List.of(), true, null
        ));

        assertEquals("Fresh finds", saved.heroTitle());
        assertEquals("/collections", saved.heroButtonUrl());
        assertEquals(List.of("/uploads/homepage/hero.webp"), saved.heroImageUrls());
        assertEquals(List.of(), saved.newArrivalProductIds());
        assertEquals(List.of(), saved.featuredProductIds());
        verify(settingsRepository).save(any(HomePageSettings.class));
    }

    @Test
    void rejectsUnsafeHomepageButtonUrls() {
        HomePageSettingsRepository settingsRepository = mock(HomePageSettingsRepository.class);
        ProductRepository productRepository = mock(ProductRepository.class);
        HomePageSettingsService service = new HomePageSettingsService(settingsRepository, productRepository);

        assertThrows(IllegalArgumentException.class, () -> service.saveSettings(new HomePageSettingsRequest(
                "", "", "", "", "javascript:alert(1)", false,
                "New Arrivals", List.of(), false, "Featured Picks", List.of(), false, null
        )));
    }

    @Test
    void preservesLegacyImageAndSavesOrderedImagesAndClear() {
        HomePageSettingsRepository repository = mock(HomePageSettingsRepository.class);
        HomePageSettings settings = new HomePageSettings();
        settings.setHeroImageUrl("/old.webp");
        when(repository.findById((short) 1)).thenReturn(Optional.of(settings));
        when(repository.save(any(HomePageSettings.class))).thenAnswer(invocation -> invocation.getArgument(0));
        HomePageSettingsService service = new HomePageSettingsService(repository, mock(ProductRepository.class));
        assertEquals(List.of("/old.webp"), service.getSettings().heroImageUrls());

        HomePageSettingsResponse saved = service.saveSettings(new HomePageSettingsRequest(
                "", "", "/old.webp", "", "/collections", true,
                "New Arrivals", List.of(), true, "Featured Picks", List.of(), true,
                List.of("/second.webp", "/old.webp")
        ));
        assertEquals(List.of("/second.webp", "/old.webp"), saved.heroImageUrls());
        assertEquals("/second.webp", saved.heroImageUrl());
        assertEquals(saved.heroImageUrls(), service.getSettings().heroImageUrls());

        HomePageSettingsResponse cleared = service.saveSettings(new HomePageSettingsRequest(
                "", "", "/second.webp", "", "/collections", true,
                "New Arrivals", List.of(), true, "Featured Picks", List.of(), true, List.of()
        ));
        assertEquals(List.of(), cleared.heroImageUrls());
        assertEquals("", cleared.heroImageUrl());
        assertEquals(List.of(), service.getSettings().heroImageUrls());
    }

    @Test
    void rejectsTooManyOrMalformedImages() {
        HomePageSettingsService service = new HomePageSettingsService(mock(HomePageSettingsRepository.class), mock(ProductRepository.class));
        for (List<String> images : List.of(java.util.Collections.nCopies(11, "/image.webp"), List.of("/one\n/two"))) {
            assertThrows(IllegalArgumentException.class, () -> service.saveSettings(new HomePageSettingsRequest(
                    "", "", "", "", "/collections", true,
                    "New Arrivals", List.of(), true, "Featured Picks", List.of(), true, images
            )));
        }
    }
}

