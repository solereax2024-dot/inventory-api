package com.solereax.inventory.inventory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ProductClassificationServiceTest {
    @Test
    void createsNormalizedCategoryNames() {
        ProductCategoryRepository categoryRepository = mock(ProductCategoryRepository.class);
        ProductTypeRepository typeRepository = mock(ProductTypeRepository.class);
        when(categoryRepository.existsByNameIgnoreCase("SPORTS_GEAR")).thenReturn(false);
        when(categoryRepository.save(any(ProductCategory.class))).thenAnswer(invocation -> invocation.getArgument(0));
        ProductClassificationService service = new ProductClassificationService(categoryRepository, typeRepository);

        ProductClassificationService.CategoryDto created = service.createCategory("Sports Gear");

        assertEquals("SPORTS_GEAR", created.name());
        verify(categoryRepository).save(any(ProductCategory.class));
    }

    @Test
    void createsNewProductTypesUnderTheirCategory() {
        ProductCategoryRepository categoryRepository = mock(ProductCategoryRepository.class);
        ProductTypeRepository typeRepository = mock(ProductTypeRepository.class);
        ProductCategory category = new ProductCategory();
        category.setId(7L);
        category.setName("SPORTS_GEAR");
        when(categoryRepository.findById(7L)).thenReturn(Optional.of(category));
        when(typeRepository.existsByCategory_IdAndNameIgnoreCase(7L, "PADDLE")).thenReturn(false);
        when(typeRepository.save(any(ProductType.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(typeRepository.findByCategory_IdOrderByNameAsc(7L)).thenAnswer(invocation -> {
            ProductType productType = new ProductType();
            productType.setName("PADDLE");
            return List.of(productType);
        });
        ProductClassificationService service = new ProductClassificationService(categoryRepository, typeRepository);

        ProductClassificationService.CategoryDto updated = service.createProductType(7L, "Paddle");

        assertEquals(List.of("PADDLE"), updated.productTypes());
        verify(typeRepository).save(any(ProductType.class));
    }

    @Test
    void rejectsDuplicateCategories() {
        ProductCategoryRepository categoryRepository = mock(ProductCategoryRepository.class);
        ProductTypeRepository typeRepository = mock(ProductTypeRepository.class);
        when(categoryRepository.existsByNameIgnoreCase("FOOTWEAR")).thenReturn(true);
        ProductClassificationService service = new ProductClassificationService(categoryRepository, typeRepository);

        assertThrows(IllegalArgumentException.class, () -> service.createCategory("Footwear"));
    }
}

