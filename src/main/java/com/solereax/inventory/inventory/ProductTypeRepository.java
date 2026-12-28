package com.solereax.inventory.inventory;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductTypeRepository extends JpaRepository<ProductType, Long> {
    List<ProductType> findByCategory_IdOrderByNameAsc(Long categoryId);
    boolean existsByCategory_IdAndNameIgnoreCase(Long categoryId, String name);
}
