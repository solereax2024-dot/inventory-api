package com.solereax.inventory.inventory;

import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/product-classifications")
public class AdminProductClassificationController {
    private final ProductClassificationService classificationService;

    public AdminProductClassificationController(ProductClassificationService classificationService) {
        this.classificationService = classificationService;
    }

    @GetMapping
    public List<ProductClassificationService.CategoryDto> listClassifications() {
        return classificationService.listClassifications();
    }

    @PostMapping("/categories")
    public ProductClassificationService.CategoryDto createCategory(@RequestBody Map<String, String> body) {
        return classificationService.createCategory(body == null ? null : body.get("name"));
    }

    @PostMapping("/categories/{categoryId}/types")
    public ProductClassificationService.CategoryDto createProductType(
            @PathVariable Long categoryId,
            @RequestBody Map<String, String> body
    ) {
        return classificationService.createProductType(categoryId, body == null ? null : body.get("name"));
    }
}
