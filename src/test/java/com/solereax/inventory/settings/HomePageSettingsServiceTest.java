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
                true, "New Arrivals", List.of(), true, "Featured Picks", List.of(), true
        ));

        assertEquals("Fresh finds", saved.heroTitle());
        assertEquals("/collections", saved.heroButtonUrl());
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
                "New Arrivals", List.of(), false, "Featured Picks", List.of(), false
        )));
    }
}

