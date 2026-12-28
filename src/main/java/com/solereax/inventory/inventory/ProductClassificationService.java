package com.solereax.inventory.inventory;

import com.solereax.inventory.shared.NotFoundException;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductClassificationService {
    private final ProductCategoryRepository categoryRepository;
    private final ProductTypeRepository typeRepository;

    public ProductClassificationService(ProductCategoryRepository categoryRepository, ProductTypeRepository typeRepository) {
        this.categoryRepository = categoryRepository;
        this.typeRepository = typeRepository;
    }

    public record CategoryDto(Long id, String name, List<String> productTypes) {}

    @Transactional(readOnly = true)
    public List<CategoryDto> listClassifications() {
        return categoryRepository.findAll(Sort.by(Sort.Direction.ASC, "name")).stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public CategoryDto createCategory(String input) {
        String name = normalizeName(input, 30, "Category");
        if (categoryRepository.existsByNameIgnoreCase(name)) {
            throw new IllegalArgumentException("Category already exists: " + name);
        }
        ProductCategory category = new ProductCategory();
        category.setName(name);
        return toDto(categoryRepository.save(category));
    }

    @Transactional
    public CategoryDto createProductType(Long categoryId, String input) {
        ProductCategory category = categoryRepository.findById(categoryId)
                .orElseThrow(() -> new NotFoundException("Product category not found: " + categoryId));
        String name = normalizeName(input, 50, "Product type");
        if (typeRepository.existsByCategory_IdAndNameIgnoreCase(categoryId, name)) {
            throw new IllegalArgumentException("Product type already exists in this category: " + name);
        }
        ProductType productType = new ProductType();
        productType.setCategory(category);
        productType.setName(name);
        typeRepository.save(productType);
        return toDto(category);
    }

    private CategoryDto toDto(ProductCategory category) {
        List<String> productTypes = typeRepository.findByCategory_IdOrderByNameAsc(category.getId()).stream()
                .map(ProductType::getName)
                .toList();
        return new CategoryDto(category.getId(), category.getName(), productTypes);
    }

    private String normalizeName(String input, int maxLength, String label) {
        String source = input == null ? "" : input.trim();
        if (source.isBlank()) {
            throw new IllegalArgumentException(label + " name cannot be empty.");
        }
        String normalized = Normalizer.normalize(source, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toUpperCase(Locale.ROOT)
                .replaceAll("[^A-Z0-9]+", "_")
                .replaceAll("^_+|_+$", "");
        if (normalized.isBlank()) {
            throw new IllegalArgumentException(label + " name must contain letters or numbers.");
        }
        if (normalized.length() > maxLength) {
            throw new IllegalArgumentException(label + " name must be " + maxLength + " characters or fewer.");
        }
        return normalized;
    }
}
