package com.solereax.inventory.inventory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.solereax.inventory.inventory.dto.PublicCatalogPageResponse;
import com.solereax.inventory.inventory.dto.PublicCatalogProductResponse;
import com.solereax.inventory.promotion.PromotionRepository;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

class InventoryCatalogOrderingTest {
    @Test
    void selectedCatalogProductsKeepOrderAndIncludeColorways() {
        ProductRepository products = mock(ProductRepository.class);
        InventoryService service = new InventoryService(products, mock(ProductViewSessionRepository.class),
                mock(ProductStockRepository.class), mock(StockMovementRepository.class), mock(PromotionRepository.class));
        Product first = product(1L, "First", 1);
        addStock(first, "WHITE", 2);
        Product second = product(2L, "Second", 1);
        Product inactive = product(3L, "Inactive", 1);
        inactive.setActive(false);
        when(products.findAllById(any())).thenReturn(List.of(first, inactive, second));

        List<PublicCatalogProductResponse> result = service.listPublicCatalogProductsByIds(List.of(2L, 3L, 1L, 2L, 99L));
        assertThat(result).extracting(PublicCatalogProductResponse::id).containsExactly(2L, 1L);
        assertThat(result.get(1).colorways()).contains("BLACK", "WHITE");
        assertThat(result.get(1).colorwayDetails()).containsKeys("BLACK", "WHITE");
    }

    @Test
    void availableColorwaysComeFirstAcrossCandidateBatches() {
        ProductRepository products = mock(ProductRepository.class);
        ProductViewSessionRepository views = mock(ProductViewSessionRepository.class);
        PromotionRepository promotions = mock(PromotionRepository.class);
        InventoryService service = new InventoryService(products, views, mock(ProductStockRepository.class),
                mock(StockMovementRepository.class), promotions);

        List<Product> candidates = new ArrayList<>();
        for (int i = 0; i < 241; i++) {
            candidates.add(product(i + 1L, String.format("Sold %03d", i), 0));
        }
        Product mixed = product(242L, "Z Mixed", 0);
        addStock(mixed, "WHITE", 2);
        candidates.add(mixed);

        when(products.findCatalogProductIds(nullable(String.class), nullable(String.class), nullable(String.class),
                nullable(String.class), nullable(String.class), nullable(String.class), nullable(String.class),
                nullable(String.class), any(Pageable.class))).thenAnswer(invocation -> {
            Pageable request = invocation.getArgument(8);
            int from = (int) Math.min(request.getOffset(), candidates.size());
            int to = Math.min(from + request.getPageSize(), candidates.size());
            List<Long> ids = candidates.subList(from, to).stream().map(Product::getId).toList();
            return new PageImpl<>(ids, request, candidates.size());
        });
        when(products.findAllById(any())).thenAnswer(invocation -> {
            Iterable<Long> ids = invocation.getArgument(0);
            List<Product> found = new ArrayList<>();
            ids.forEach(id -> found.add(candidates.get(id.intValue() - 1)));
            return found;
        });

        PublicCatalogPageResponse first = catalog(service, 1);
        PublicCatalogPageResponse second = catalog(service, 2);
        PublicCatalogPageResponse last = catalog(service, 243);
        assertThat(first.totalElements()).isEqualTo(243);
        assertThat(second.totalElements()).isEqualTo(243);
        assertThat(last.totalElements()).isEqualTo(243);
        assertThat(first.items().getFirst().name()).isEqualTo("Z Mixed");
        assertThat(first.items().getFirst().primaryColorway()).isEqualTo("WHITE");
        assertThat(first.items().getFirst().hasStock()).isTrue();
        assertThat(second.items().getFirst().name()).isEqualTo("Sold 000");
        assertThat(last.items().getFirst().name()).isEqualTo("Z Mixed");
        assertThat(last.items().getFirst().primaryColorway()).isEqualTo("BLACK");
        assertThat(last.items().getFirst().hasStock()).isFalse();
    }

    private PublicCatalogPageResponse catalog(InventoryService service, int page) {
        return service.listPublicCatalog(null, null, null, null, null, null, null, false,
                "COLORWAY", null, "NAME_ASC", page, 1);
    }

    private Product product(long id, String name, int quantity) {
        Product product = new Product();
        product.setId(id);
        product.setName(name);
        product.setMainColor("BLACK");
        addStock(product, "BLACK", quantity);
        return product;
    }

    private void addStock(Product product, String colorway, int quantity) {
        ProductStock stock = new ProductStock();
        stock.setProduct(product);
        stock.setColorway(colorway);
        stock.setSizeLabel("9");
        stock.setSizeGroup("STANDARD");
        stock.setQuantity(quantity);
        product.getStocks().add(stock);
    }
}
