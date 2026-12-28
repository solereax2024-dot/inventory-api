package com.solereax.inventory.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.solereax.inventory.inventory.ProductRepository;
import com.solereax.inventory.inventory.Product;
import com.solereax.inventory.inventory.ProductStock;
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
                true, "New Arrivals", List.of(), true, "Featured Picks", List.of(), true, null, null, null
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
                "New Arrivals", List.of(), false, "Featured Picks", List.of(), false, null, null, null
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
                List.of("/second.webp", "/old.webp"), null, null
        ));
        assertEquals(List.of("/second.webp", "/old.webp"), saved.heroImageUrls());
        assertEquals("/second.webp", saved.heroImageUrl());
        assertEquals(saved.heroImageUrls(), service.getSettings().heroImageUrls());

        HomePageSettingsResponse cleared = service.saveSettings(new HomePageSettingsRequest(
                "", "", "/second.webp", "", "/collections", true,
                "New Arrivals", List.of(), true, "Featured Picks", List.of(), true, List.of(), null, null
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
                    "New Arrivals", List.of(), true, "Featured Picks", List.of(), true, images, null, null
            )));
        }
    }

    @Test
    void savesOnlySelectedProductColorwaysInOrder() {
        HomePageSettingsRepository settingsRepository = mock(HomePageSettingsRepository.class);
        ProductRepository productRepository = mock(ProductRepository.class);
        Product product = new Product();
        product.setId(42L);
        product.setName("XT-6");
        product.setMainColor("BLACK");
        ProductStock black = stock(product, "BLACK");
        ProductStock gray = stock(product, "GREY");
        product.getStocks().addAll(List.of(black, gray));
        when(settingsRepository.findById((short) 1)).thenReturn(Optional.empty());
        when(productRepository.findAllById(List.of(42L))).thenReturn(List.of(product));
        when(settingsRepository.save(any(HomePageSettings.class))).thenAnswer(invocation -> invocation.getArgument(0));
        HomePageSettingsService service = new HomePageSettingsService(settingsRepository, productRepository);

        HomePageSettingsResponse saved = service.saveSettings(new HomePageSettingsRequest(
                "", "", "", "", "/collections", true, "New Arrivals", List.of(42L), true,
                "Featured Picks", List.of(), true, List.of(), List.of(
                        new HomePageProductSelection(42L, "GREY"), new HomePageProductSelection(42L, "BLACK")
                ), null
        ));

        assertEquals(List.of(42L), saved.newArrivalProductIds());
        assertEquals(List.of(new HomePageProductSelection(42L, "GREY"), new HomePageProductSelection(42L, "BLACK")), saved.newArrivalSelections());
    }

    @Test
    void rejectsColorwayThatDoesNotBelongToSelectedProduct() {
        Product product = new Product();
        product.setId(42L);
        product.setActive(true);
        product.setMainColor("BLACK");
        whenProductFound(product);
        HomePageSettingsService service = new HomePageSettingsService(mock(HomePageSettingsRepository.class), productRepository);
        assertThrows(IllegalArgumentException.class, () -> service.saveSettings(new HomePageSettingsRequest(
                "", "", "", "", "/collections", true, "New Arrivals", List.of(42L), true,
                "Featured Picks", List.of(), true, List.of(), List.of(new HomePageProductSelection(42L, "WHITE")), null
        )));
    }

    @Test
    void convertsLegacyProductPickToOnlyItsPrimaryColorway() {
        Product product = new Product();
        product.setId(42L);
        product.setMainColor("BLACK");
        product.getStocks().add(stock(product, "BLACK"));
        product.getStocks().add(stock(product, "WHITE"));
        HomePageSettings stored = new HomePageSettings();
        stored.setNewArrivalProductIds("42");
        whenProductFound(product);
        HomePageSettingsRepository settingsRepository = mock(HomePageSettingsRepository.class);
        when(settingsRepository.findById((short) 1)).thenReturn(Optional.of(stored));

        HomePageSettingsResponse response = new HomePageSettingsService(settingsRepository, productRepository).getSettings();

        assertEquals(List.of(new HomePageProductSelection(42L, "BLACK")), response.newArrivalSelections());
    }

    @Test
    void managesMobileImagesIndependentlyAndPreservesThemForLegacyClients() {
        HomePageSettingsRepository repository = mock(HomePageSettingsRepository.class);
        HomePageSettings settings = new HomePageSettings();
        settings.setHeroImageUrl("/desktop.webp");
        when(repository.findById((short) 1)).thenReturn(Optional.of(settings));
        when(repository.save(any(HomePageSettings.class))).thenAnswer(invocation -> invocation.getArgument(0));
        HomePageSettingsService service = new HomePageSettingsService(repository, mock(ProductRepository.class));
        assertEquals(List.of(), service.getSettings().mobileHeroImageUrls());
        HomePageSettingsResponse saved = service.saveSettings(imageRequest(List.of("/mobile2.webp", "/mobile1.webp")));
        assertEquals(List.of("/desktop.webp"), saved.heroImageUrls());
        assertEquals(List.of("/mobile2.webp", "/mobile1.webp"), saved.mobileHeroImageUrls());
        assertEquals(saved.mobileHeroImageUrls(), service.getSettings().mobileHeroImageUrls());
        assertEquals(saved.mobileHeroImageUrls(), service.saveSettings(imageRequest(null)).mobileHeroImageUrls());
        assertEquals(List.of(), service.saveSettings(imageRequest(List.of())).mobileHeroImageUrls());
        assertEquals(List.of("/desktop.webp"), service.getSettings().heroImageUrls());
        assertThrows(IllegalArgumentException.class, () -> service.saveSettings(imageRequest(java.util.Collections.nCopies(11, "/mobile.webp"))));
        assertThrows(IllegalArgumentException.class, () -> service.saveSettings(imageRequest(List.of("/one\n/two"))));
    }

    private HomePageSettingsRequest imageRequest(List<String> mobileImages) {
        return new HomePageSettingsRequest("", "", "/desktop.webp", "", "/collections", true,
                "New Arrivals", List.of(), true, "Featured Picks", List.of(), true,
                List.of("/desktop.webp"), List.of(), mobileImages);
    }

    private final ProductRepository productRepository = mock(ProductRepository.class);

    private void whenProductFound(Product product) {
        when(productRepository.findAllById(List.of(product.getId()))).thenReturn(List.of(product));
    }

    private ProductStock stock(Product product, String colorway) {
        ProductStock stock = new ProductStock();
        stock.setProduct(product);
        stock.setColorway(colorway);
        stock.setSizeLabel("9");
        stock.setSizeGroup("STANDARD");
        return stock;
    }
}

