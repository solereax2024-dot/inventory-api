package com.solereax.inventory.inventory;

import com.solereax.inventory.inventory.dto.AdminAdjustStockRequest;
import com.solereax.inventory.inventory.dto.AdminCreateProductRequest;
import com.solereax.inventory.inventory.dto.PublicCatalogFacetResponse;
import com.solereax.inventory.inventory.dto.PublicCatalogPageResponse;
import com.solereax.inventory.inventory.dto.PublicCatalogProductResponse;
import com.solereax.inventory.inventory.dto.SalePromotionBadgeResponse;
import com.solereax.inventory.inventory.dto.AdminUpdateColorwayDetailsRequest;
import com.solereax.inventory.inventory.dto.ColorwayDetailsResponse;
import com.solereax.inventory.inventory.dto.PublicProductResponse;
import com.solereax.inventory.inventory.dto.SizeStockResponse;
import com.solereax.inventory.pricing.PricingPolicy;
import com.solereax.inventory.promotion.Promotion;
import com.solereax.inventory.promotion.PromotionRepository;
import com.solereax.inventory.promotion.PromotionTargetingSupport;
import com.solereax.inventory.shared.NotFoundException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventoryService {
    private static final String MANUAL_STOCK_ADJUSTMENT_REASON = "Manual adjustment";
    private static final String NO_SUPPLIER_REFERENCE = "__NO_SUPPLIER__";
    private static final int MAX_PUBLIC_PRODUCTS_BY_IDS = 120;
    private static final int MIN_SPECIAL_CATALOG_CANDIDATES = 96;
    private static final int MAX_SPECIAL_CATALOG_CANDIDATES = 240;

    private final ProductRepository productRepository;
    private final ProductViewSessionRepository productViewSessionRepository;
    private final ProductStockRepository productStockRepository;
    private final StockMovementRepository stockMovementRepository;
    private final PromotionRepository promotionRepository;

    public InventoryService(
            ProductRepository productRepository,
            ProductViewSessionRepository productViewSessionRepository,
            ProductStockRepository productStockRepository,
            StockMovementRepository stockMovementRepository,
            PromotionRepository promotionRepository
    ) {
        this.productRepository = productRepository;
        this.productViewSessionRepository = productViewSessionRepository;
        this.productStockRepository = productStockRepository;
        this.stockMovementRepository = stockMovementRepository;
        this.promotionRepository = promotionRepository;
    }

    @Transactional(readOnly = true)
    public List<PublicProductResponse> listPublicProducts() {
        List<Product> products = productRepository.findByActiveTrueOrderByNameAsc();
        List<Promotion> visibleSalePromotions = loadVisibleSalePromotions();
        Map<Long, Long> viewCountByProductId = mapViewCountByProductId(products);
        Map<Long, Integer> recentSoldByStockId = mapRecentReservationSoldByStockId(products);
        return products
                .stream()
                .map(product -> toPublicResponse(
                        product,
                        viewCountByProductId.getOrDefault(product.getId(), 0L),
                        visibleSalePromotions,
                        recentSoldByStockId
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<PublicProductResponse> listPublicProductsByIds(List<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return Collections.emptyList();
        }

        List<Long> orderedIds = productIds.stream()
                .filter(id -> id != null && id > 0)
                .distinct()
                .limit(MAX_PUBLIC_PRODUCTS_BY_IDS)
                .toList();
        if (orderedIds.isEmpty()) {
            return Collections.emptyList();
        }

        List<Product> orderedProducts = loadActiveProductsPreservingOrder(orderedIds);
        if (orderedProducts.isEmpty()) {
            return Collections.emptyList();
        }

        List<Promotion> visibleSalePromotions = loadVisibleSalePromotions();
        Map<Long, Long> viewCountByProductId = mapViewCountByProductId(orderedProducts);
        Map<Long, Integer> recentSoldByStockId = mapRecentReservationSoldByStockId(orderedProducts);
        return orderedProducts.stream()
                .map(product -> toPublicResponse(
                        product,
                        viewCountByProductId.getOrDefault(product.getId(), 0L),
                        visibleSalePromotions,
                        recentSoldByStockId
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<PublicCatalogProductResponse> listPublicCatalogProductsByIds(List<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> orderedIds = productIds.stream()
                .filter(id -> id != null && id > 0)
                .distinct()
                .limit(MAX_PUBLIC_PRODUCTS_BY_IDS)
                .toList();
        if (orderedIds.isEmpty()) {
            return Collections.emptyList();
        }
        List<Product> products = loadActiveProductsPreservingOrder(orderedIds);
        if (products.isEmpty()) {
            return Collections.emptyList();
        }
        List<Promotion> promotions = loadVisibleSalePromotions();
        Map<Long, Long> viewCounts = mapViewCountByProductId(products);
        return products.stream()
                .map(product -> toCatalogResponse(product, viewCounts.getOrDefault(product.getId(), 0L), promotions))
                .toList();
    }

    @Transactional(readOnly = true)
    public PublicCatalogPageResponse listPublicCatalog(
            String brand,
            String department,
            String category,
            String productType,
            String colorway,
            String sizeFilter,
            String stock,
            Boolean sale,
            String view,
            String search,
            String sort,
            int page,
            int pageSize
    ) {
        int safePageSize = Math.max(1, Math.min(pageSize, 48));
        int safePage = Math.max(1, page);
        Pageable pageable = PageRequest.of(safePage - 1, safePageSize, resolveCatalogSort(sort));
        String searchPattern = buildSearchPattern(search);
        boolean colorwayView = "COLORWAY".equalsIgnoreCase(trimToNull(view));

        String normalizedBrand = normalizeLower(brand);
        String normalizedDepartment = normalizeUpper(department);
        String normalizedCategory = normalizeUpper(category);
        String normalizedProductType = normalizeUpper(productType);
        String normalizedColorway = normalizeUpper(colorway);
        String normalizedSize = normalizeUpper(sizeFilter);
        String normalizedStock = normalizeStockFilter(stock);

        if (colorwayView) {
            return listPublicCatalogColorwayView(
                    normalizedBrand,
                    normalizedDepartment,
                    normalizedCategory,
                    normalizedProductType,
                    normalizedColorway,
                    normalizedSize,
                    normalizedStock,
                    Boolean.TRUE.equals(sale),
                    searchPattern,
                    sort,
                    safePage,
                    safePageSize
            );
        }

        if (Boolean.TRUE.equals(sale)) {
            return listPublicCatalogSaleFiltered(
                    normalizedBrand,
                    normalizedDepartment,
                    normalizedCategory,
                    normalizedProductType,
                    normalizedColorway,
                    normalizedSize,
                    normalizedStock,
                    searchPattern,
                    sort,
                    safePage,
                    safePageSize
            );
        }

        Page<Long> idPage = findCatalogProductIdPage(
                normalizedBrand,
                normalizedDepartment,
                normalizedCategory,
                normalizedProductType,
                normalizedColorway,
                normalizedSize,
                normalizedStock,
                searchPattern,
                sort,
                pageable
        );

        List<Long> pageIds = idPage.getContent();
        if (pageIds.isEmpty()) {
            return new PublicCatalogPageResponse(Collections.emptyList(), idPage.getTotalElements(), safePage, safePageSize);
        }

        List<Product> orderedProducts = loadProductsPreservingOrder(pageIds, false);

        List<Promotion> visibleSalePromotions = loadVisibleSalePromotions();

        Map<Long, Long> viewCountByProductId = mapViewCountByProductId(orderedProducts);
        List<PublicCatalogProductResponse> items = orderedProducts.stream()
                .map(product -> toCatalogResponse(
                        product,
                        viewCountByProductId.getOrDefault(product.getId(), 0L),
                        visibleSalePromotions
                ))
                .toList();

        return new PublicCatalogPageResponse(items, idPage.getTotalElements(), safePage, safePageSize);
    }

    private PublicCatalogPageResponse listPublicCatalogColorwayView(
            String brand,
            String department,
            String category,
            String productType,
            String colorway,
            String sizeFilter,
            String stockFilter,
            boolean saleOnly,
            String searchPattern,
            String sort,
            int page,
            int pageSize
    ) {
        List<Promotion> visibleSalePromotions = loadVisibleSalePromotions();
        List<PublicCatalogProductResponse> colorwayItems = new ArrayList<>();
        int candidatePage = 0;
        Page<Long> candidateIdPage;
        do {
            Pageable candidates = PageRequest.of(candidatePage++, MAX_SPECIAL_CATALOG_CANDIDATES, resolveCatalogSort(sort));
            candidateIdPage = findCatalogProductIdPage(
                    brand, department, category, productType, colorway, sizeFilter,
                    stockFilter, searchPattern, sort, candidates
            );
            List<Product> orderedProducts = loadProductsPreservingOrder(candidateIdPage.getContent(), false);
            Map<Long, Long> viewCountByProductId = mapViewCountByProductId(orderedProducts);
            List<PublicCatalogProductResponse> matchedItems = orderedProducts.stream()
                    .map(product -> toCatalogResponse(
                            product,
                            viewCountByProductId.getOrDefault(product.getId(), 0L),
                            visibleSalePromotions
                    ))
                    .filter(item -> !saleOnly || (item.salePromotions() != null && !item.salePromotions().isEmpty()))
                    .filter(item -> !saleOnly || item.hasStock())
                    .toList();

            expandCatalogItemsToColorwayEntries(matchedItems, colorway).stream()
                    .filter(item -> !saleOnly || item.hasStock())
                    .forEach(colorwayItems::add);
        } while (candidateIdPage.hasNext());

        // List.sort is stable, so the requested sort remains intact within each stock group.
        colorwayItems.sort(Comparator.comparing(PublicCatalogProductResponse::hasStock).reversed());
        int fromIndex = (int) Math.min((long) (page - 1) * pageSize, colorwayItems.size());
        int toIndex = Math.min(fromIndex + pageSize, colorwayItems.size());
        List<PublicCatalogProductResponse> pageItems = colorwayItems.subList(fromIndex, toIndex);

        return new PublicCatalogPageResponse(pageItems, colorwayItems.size(), page, pageSize);
    }

    private List<PublicCatalogProductResponse> expandCatalogItemsToColorwayEntries(
            List<PublicCatalogProductResponse> items,
            String requestedColorway
    ) {
        List<PublicCatalogProductResponse> expanded = new ArrayList<>();
        String normalizedRequestedColorway = trimToNull(requestedColorway);
        Set<String> seenEntries = new LinkedHashSet<>();

        for (PublicCatalogProductResponse item : items) {
            LinkedHashSet<String> availableColorways = new LinkedHashSet<>();
            if (item.colorways() != null) {
                item.colorways().forEach(color -> availableColorways.add(normalizeColorway(color)));
            }
            availableColorways.add(normalizeColorway(item.primaryColorway()));
            if (availableColorways.size() > 1) {
                availableColorways.remove("DEFAULT");
            }

            for (String normalizedColorway : availableColorways) {
                if (normalizedRequestedColorway != null && !normalizedRequestedColorway.equals(normalizedColorway)) {
                    continue;
                }
                String dedupeKey = item.id() + "::" + normalizedColorway;
                if (!seenEntries.add(dedupeKey)) {
                    continue;
                }

                ColorwayDetailsResponse details = findColorwayDetails(item.colorwayDetails(), normalizedColorway);
                String imageUrl = findColorwayImage(item.colorwayImages(), normalizedColorway, item.imageUrl());

                String description = details != null && trimToNull(details.description()) != null
                        ? details.description()
                        : item.description();
                String department = details != null && trimToNull(details.department()) != null
                        ? details.department()
                        : item.department();
                String category = details != null && trimToNull(details.category()) != null
                        ? details.category()
                        : item.category();
                String productType = details != null && trimToNull(details.productType()) != null
                        ? details.productType()
                        : item.productType();
                BigDecimal minPrice = details == null
                        ? item.minPrice()
                        : (details.minPrice() != null ? details.minPrice() : (details.price() != null ? details.price() : item.minPrice()));
                BigDecimal maxPrice = details == null
                        ? item.maxPrice()
                        : (details.maxPrice() != null ? details.maxPrice() : (details.price() != null ? details.price() : item.maxPrice()));
                boolean hasStock = details != null ? details.hasStock() : item.hasStock();

                Map<String, String> colorwayImages = imageUrl == null
                        ? Collections.emptyMap()
                        : Map.of(normalizedColorway, imageUrl);
                Map<String, ColorwayDetailsResponse> colorwayDetails = details == null
                        ? Collections.emptyMap()
                        : Map.of(normalizedColorway, details);

                expanded.add(new PublicCatalogProductResponse(
                        item.id(),
                        item.name(),
                        item.brand(),
                        description,
                        item.mainColor(),
                        department,
                        category,
                        productType,
                        imageUrl,
                        colorwayImages,
                        colorwayDetails,
                        List.of(normalizedColorway),
                        normalizedColorway,
                        minPrice,
                        maxPrice,
                        hasStock,
                        item.viewCount(),
                        item.salePromotions()
                ));
            }
        }

        return expanded;
    }

    private ColorwayDetailsResponse findColorwayDetails(Map<String, ColorwayDetailsResponse> byColorway, String colorway) {
        if (byColorway == null || byColorway.isEmpty()) {
            return null;
        }
        String normalized = normalizeColorway(colorway);
        for (Map.Entry<String, ColorwayDetailsResponse> entry : byColorway.entrySet()) {
            if (normalized.equals(normalizeColorway(entry.getKey()))) {
                return entry.getValue();
            }
        }
        for (Map.Entry<String, ColorwayDetailsResponse> entry : byColorway.entrySet()) {
            if ("DEFAULT".equals(normalizeColorway(entry.getKey()))) {
                return entry.getValue();
            }
        }
        return null;
    }

    private String findColorwayImage(Map<String, String> byColorway, String colorway, String fallbackImageUrl) {
        if (byColorway != null && !byColorway.isEmpty()) {
            String normalized = normalizeColorway(colorway);
            for (Map.Entry<String, String> entry : byColorway.entrySet()) {
                if (normalized.equals(normalizeColorway(entry.getKey()))) {
                    String exact = trimToNull(entry.getValue());
                    if (exact != null) {
                        return exact;
                    }
                }
            }
        }
        return trimToNull(fallbackImageUrl);
    }

    private PublicCatalogPageResponse listPublicCatalogSaleFiltered(
            String brand,
            String department,
            String category,
            String productType,
            String colorway,
            String sizeFilter,
            String stockFilter,
            String searchPattern,
            String sort,
            int page,
            int pageSize
    ) {
        Pageable allCandidates = PageRequest.of(0, resolveSpecialCatalogCandidateLimit(page, pageSize), resolveCatalogSort(sort));
        Page<Long> candidateIdPage = findCatalogProductIdPage(
                brand,
                department,
                category,
                productType,
                colorway,
                sizeFilter,
                stockFilter,
                searchPattern,
                sort,
                allCandidates
        );

        List<Long> candidateIds = candidateIdPage.getContent();
        if (candidateIds.isEmpty()) {
            return new PublicCatalogPageResponse(Collections.emptyList(), 0, page, pageSize);
        }

        List<Product> orderedProducts = loadProductsPreservingOrder(candidateIds, false);

        List<Promotion> visibleSalePromotions = loadVisibleSalePromotions();
        Map<Long, Long> viewCountByProductId = mapViewCountByProductId(orderedProducts);

        List<PublicCatalogProductResponse> matchedItems = orderedProducts.stream()
                .map(product -> toCatalogResponse(
                        product,
                        viewCountByProductId.getOrDefault(product.getId(), 0L),
                        visibleSalePromotions
                ))
                .filter(item -> item.salePromotions() != null && !item.salePromotions().isEmpty())
                .filter(PublicCatalogProductResponse::hasStock)
                .toList();

        int fromIndex = Math.min((page - 1) * pageSize, matchedItems.size());
        int toIndex = Math.min(fromIndex + pageSize, matchedItems.size());
        List<PublicCatalogProductResponse> pageItems = matchedItems.subList(fromIndex, toIndex);

        return new PublicCatalogPageResponse(pageItems, matchedItems.size(), page, pageSize);
    }

    @Transactional(readOnly = true)
    public PublicCatalogFacetResponse getPublicCatalogFacets() {
        return new PublicCatalogFacetResponse(
                productRepository.findDistinctActiveBrands(),
                productRepository.findDistinctActiveDepartments(),
                productRepository.findDistinctActiveCategories(),
                productRepository.findDistinctActiveProductTypes(),
                productRepository.findDistinctActiveColorways()
        );
    }

    @Transactional(readOnly = true)
    public PublicProductResponse getPublicProduct(Long productId) {
        Product product = productRepository.findByIdAndActiveTrue(productId)
                .orElseThrow(() -> new NotFoundException("Product not found: " + productId));
        long viewCount = product.getId() == null ? 0L : productViewSessionRepository.countByProductId(product.getId());
        Map<Long, Integer> recentSoldByStockId = mapRecentReservationSoldByStockId(List.of(product));
        return toPublicResponse(product, viewCount, loadVisibleSalePromotions(), recentSoldByStockId);
    }

    @Transactional(readOnly = true)
    public List<PublicProductResponse> listAdminProducts() {
        List<Product> products = productRepository.findAll(Sort.by(Sort.Direction.ASC, "name"));
        Map<Long, Long> viewCountByProductId = mapViewCountByProductId(products);
        return products
                .stream()
                .map(product -> toAdminResponse(product, viewCountByProductId.getOrDefault(product.getId(), 0L)))
                .toList();
    }

    private int resolveSpecialCatalogCandidateLimit(int page, int pageSize) {
        int requestedWindow = Math.max(page, 1) * Math.max(pageSize, 1) * 6;
        return Math.max(MIN_SPECIAL_CATALOG_CANDIDATES, Math.min(requestedWindow, MAX_SPECIAL_CATALOG_CANDIDATES));
    }

    private Page<Long> findCatalogProductIdPage(
            String brand,
            String department,
            String category,
            String productType,
            String colorway,
            String sizeFilter,
            String stockFilter,
            String searchPattern,
            String sort,
            Pageable pageable
    ) {
        if (isViewsDescSort(sort)) {
            Pageable pageOnly = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize());
            return productRepository.findCatalogProductIdsOrderByViewsDesc(
                    brand,
                    department,
                    category,
                    productType,
                    colorway,
                    sizeFilter,
                    stockFilter,
                    searchPattern,
                    pageOnly
            );
        }

        return productRepository.findCatalogProductIds(
                brand,
                department,
                category,
                productType,
                colorway,
                sizeFilter,
                stockFilter,
                searchPattern,
                pageable
        );
    }

    private List<Product> loadActiveProductsPreservingOrder(List<Long> ids) {
        return loadProductsPreservingOrder(ids, true);
    }

    private List<Product> loadProductsPreservingOrder(List<Long> ids, boolean activeOnly) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }

        Map<Long, Product> productById = new HashMap<>();
        productRepository.findAllById(ids).forEach(product -> {
            if (!activeOnly || product.isActive()) {
                productById.put(product.getId(), product);
            }
        });

        List<Product> orderedProducts = new ArrayList<>(ids.size());
        for (Long id : ids) {
            Product product = productById.get(id);
            if (product != null) {
                orderedProducts.add(product);
            }
        }
        return orderedProducts;
    }

    @Transactional
    public PublicProductResponse createProduct(AdminCreateProductRequest request) {
        String normalizedName = request.name().trim();
        String normalizedBrand = trimToNull(request.brand());
        Product product = productRepository.findByBrandAndNameIgnoreCase(normalizedBrand, normalizedName)
                .orElseGet(Product::new);
        if (product.getId() == null) {
            applyProductFields(product, request);
        } else {
            mergeProductFields(product, request);
        }
        applyColorwayImages(product, request, true);
        upsertColorwayDetails(
                product,
                product.getMainColor(),
                request.description(),
                request.department(),
                request.category(),
                request.productType(),
                request.price()
        );
        Product saved = productRepository.save(product);
        initializeDefaultStocks(saved);
        return toAdminResponse(saved);
    }

    @Transactional
    public PublicProductResponse updateProduct(Long productId, AdminCreateProductRequest request) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new NotFoundException("Product not found: " + productId));
        applyProductFields(product, request);
        applyColorwayImages(product, request, false);
        Product saved = productRepository.save(product);
        return toAdminResponse(saved);
    }

    @Transactional
    public PublicProductResponse updateProductColorwayImage(Long productId, String colorway, String imageUrl) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new NotFoundException("Product not found: " + productId));
        upsertColorwayImage(product, colorway, imageUrl);
        Product saved = productRepository.save(product);
        return toAdminResponse(saved);
    }

    @Transactional
    public PublicProductResponse updateProductColorwayDetails(Long productId, AdminUpdateColorwayDetailsRequest request) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new NotFoundException("Product not found: " + productId));
        upsertColorwayDetails(
                product,
                request.colorway(),
                request.description(),
                request.department(),
                request.category(),
                request.productType(),
                request.price()
        );
        Product saved = productRepository.save(product);
        return toAdminResponse(saved);
    }

    @Transactional
    public PublicProductResponse deleteProductColorway(Long productId, String colorwayInput) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new NotFoundException("Product not found: " + productId));

        String normalizedColorway = normalizeColorway(colorwayInput);
        boolean hasMatchingData = product.getStocks().stream().anyMatch(stock -> normalizedColorway.equals(stock.getColorway()))
                || product.getColorwayImages().stream().anyMatch(image -> normalizedColorway.equals(image.getColorway()))
                || product.getColorwayDetails().stream().anyMatch(detail -> normalizedColorway.equals(normalizeColorway(detail.getColorway())))
                || normalizedColorway.equals(normalizeColorway(product.getMainColor()));

        if (!hasMatchingData) {
            throw new NotFoundException("Colorway not found: " + normalizedColorway);
        }

        product.getStocks().removeIf(stock -> normalizedColorway.equals(stock.getColorway()));
        product.getColorwayImages().removeIf(image -> normalizedColorway.equals(image.getColorway()));
        product.getColorwayDetails().removeIf(detail -> normalizedColorway.equals(normalizeColorway(detail.getColorway())));

        if (normalizedColorway.equals(normalizeColorway(product.getMainColor()))) {
            product.setMainColor(findReplacementMainColor(product));
            product.setImageUrl(findReplacementImageUrl(product));
        }

        product.setUpdatedAt(Instant.now());
        Product saved = productRepository.save(product);
        return toAdminResponse(saved);
    }

    @Transactional
    public PublicProductResponse adjustStock(Long productId, AdminAdjustStockRequest request, String changedBy) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new NotFoundException("Product not found: " + productId));

        String normalizedSize = UsSizeStandard.normalizeAndValidate(request.size());
        String normalizedColorway = ColorwayStandard.normalizeAndValidate(request.colorway());
        String normalizedSupplier = trimToNull(request.supplier());
        boolean noSupplierReference = NO_SUPPLIER_REFERENCE.equals(request.referenceSupplier());
        String referenceSupplier = noSupplierReference ? null : trimToNull(request.referenceSupplier());
        if (request.quantityChange() > 0 && normalizedSupplier == null) {
            throw new IllegalArgumentException("Supplier is required when adding stock.");
        }
        StockSizeGroup sizeGroup = resolveStockSizeGroup(product, normalizedColorway, request.sizeGroup());
        List<ProductStock> matchingStocks = productStockRepository.findAllForUpdate(
                productId,
                normalizedColorway,
                normalizedSize,
                sizeGroup.name()
        );

        if (Boolean.TRUE.equals(request.forceResetAll())) {
            Instant now = Instant.now();
            for (ProductStock stock : matchingStocks) {
                stock.setQuantity(0);
                stock.setPrice(null);
                stock.setMarkup(null);
                stock.setSupplier(null);
                stock.setUpdatedAt(now);
                productStockRepository.save(stock);
            }
            return toAdminResponse(productRepository.findById(productId)
                    .orElseThrow(() -> new NotFoundException("Product not found: " + productId)));
        }

        if (request.quantityChange() == 0
                && request.price() != null
                && referenceSupplier == null
                && matchingStocks.size() > 1
                && normalizedSupplier == null
                && !Boolean.TRUE.equals(request.clearSupplier())) {
            BigDecimal normalizedPrice = normalizePrice(request.price());
            BigDecimal normalizedMarkup = normalizeMarkup(request.markup());
            for (ProductStock stock : matchingStocks) {
                stock.setPrice(normalizedPrice);
                if (normalizedMarkup != null) {
                    stock.setMarkup(normalizedMarkup);
                }
                stock.setUpdatedAt(Instant.now());
                productStockRepository.save(stock);
            }
            return toAdminResponse(productRepository.findById(productId)
                    .orElseThrow(() -> new NotFoundException("Product not found: " + productId)));
        }

        ProductStock stock = resolveStockForAdjustment(
                product,
                productId,
                normalizedColorway,
                normalizedSize,
                sizeGroup.name(),
                matchingStocks,
                normalizedSupplier,
                referenceSupplier,
                noSupplierReference,
                request.quantityChange()
        );

        int newQuantity = stock.getQuantity() + request.quantityChange();
        if (newQuantity < 0) {
            throw new IllegalArgumentException(
                    "Stock cannot go below zero for colorway " + normalizedColorway + " size " + normalizedSize
            );
        }

        stock.setQuantity(newQuantity);
        if (Boolean.TRUE.equals(request.clearPrice())) {
            stock.setPrice(null);
        } else if (request.price() != null) {
            stock.setPrice(normalizePrice(request.price()));
        }
        if (request.markup() != null) {
            stock.setMarkup(normalizeMarkup(request.markup()));
        }
        if (Boolean.TRUE.equals(request.clearSupplier())) {
            stock.setSupplier(null);
        } else if (request.quantityChange() > 0 && normalizedSupplier != null) {
            stock.setSupplier(normalizedSupplier);
        } else if (request.quantityChange() == 0 && normalizedSupplier != null) {
            stock.setSupplier(normalizedSupplier);
        }
        stock.setUpdatedAt(Instant.now());
        ProductStock savedStock = productStockRepository.save(stock);

        if (request.quantityChange() != 0) {
            StockMovement movement = new StockMovement();
            movement.setProductStock(savedStock);
            movement.setQuantityChange(request.quantityChange());
            movement.setReason(MANUAL_STOCK_ADJUSTMENT_REASON);
            movement.setChangedBy(changedBy);
            stockMovementRepository.save(movement);
        }

        return toAdminResponse(productRepository.findById(productId)
                .orElseThrow(() -> new NotFoundException("Product not found: " + productId)));
    }

    @Transactional
    public void deleteProduct(Long productId) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new NotFoundException("Product not found: " + productId));
        productStockRepository.deleteByProductId(productId);
        productRepository.delete(product);
    }

    private void applyProductFields(Product product, AdminCreateProductRequest request) {
        product.setName(request.name().trim());
        product.setBrand(trimToNull(request.brand()));
        product.setDescription(trimToNull(request.description()));
        product.setMainColor(trimToNull(request.mainColor()));
        product.setDepartment(trimToNull(request.department()));
        product.setCategory(trimToNull(request.category()));
        product.setProductType(trimToNull(request.productType()));
        product.setPrice(normalizePrice(request.price()));
        String imageUrl = trimToNull(request.imageUrl());
        if (imageUrl != null) {
            product.setImageUrl(imageUrl);
        }
        if (request.active() != null) {
            product.setActive(request.active());
        }
        product.setUpdatedAt(Instant.now());
    }

    private void mergeProductFields(Product product, AdminCreateProductRequest request) {
        product.setName(request.name().trim());
        String brand = trimToNull(request.brand());
        if (brand != null) {
            product.setBrand(brand);
        }
        String description = trimToNull(request.description());
        if (description != null) {
            product.setDescription(description);
        }
        String mainColor = trimToNull(request.mainColor());
        if (mainColor != null) {
            product.setMainColor(mainColor);
        }
        String department = trimToNull(request.department());
        if (department != null) {
            product.setDepartment(department);
        }
        String category = trimToNull(request.category());
        if (category != null) {
            product.setCategory(category);
        }
        String productType = trimToNull(request.productType());
        if (productType != null) {
            product.setProductType(productType);
        }
        if (request.price() != null) {
            product.setPrice(normalizePrice(request.price()));
        }
        String imageUrl = trimToNull(request.imageUrl());
        if (imageUrl != null && product.getImageUrl() == null) {
            product.setImageUrl(imageUrl);
        }
        if (request.active() != null) {
            product.setActive(request.active());
        }
        product.setUpdatedAt(Instant.now());
    }

    private void applyColorwayImages(Product product, AdminCreateProductRequest request, boolean includeLegacyFallback) {
        Map<String, String> requestImages = request.colorwayImages() == null
                ? Collections.emptyMap()
                : request.colorwayImages();
        requestImages.forEach((colorway, imageUrl) -> upsertColorwayImage(product, colorway, imageUrl));

        if (!includeLegacyFallback) {
            return;
        }
        String fallbackImageUrl = trimToNull(request.imageUrl());
        if (fallbackImageUrl == null) {
            return;
        }
        String targetColorway = trimToNull(request.mainColor());
        upsertColorwayImage(product, targetColorway == null ? "DEFAULT" : targetColorway, fallbackImageUrl);
        if (product.getImageUrl() == null) {
            product.setImageUrl(fallbackImageUrl);
        }
    }

    private void upsertColorwayImage(Product product, String colorwayInput, String imageUrlInput) {
        String imageUrl = trimToNull(imageUrlInput);
        if (imageUrl == null) {
            return;
        }
        String normalizedColorway = normalizeColorway(colorwayInput);
        ProductColorwayImage target = product.getColorwayImages().stream()
                .filter(entry -> normalizedColorway.equals(entry.getColorway()))
                .findFirst()
                .orElse(null);
        if (target == null) {
            target = new ProductColorwayImage();
            target.setProduct(product);
            target.setColorway(normalizedColorway);
            product.getColorwayImages().add(target);
        }
        target.setImageUrl(imageUrl);
        target.setUpdatedAt(Instant.now());
    }

    private void upsertColorwayDetails(
            Product product,
            String colorwayInput,
            String descriptionInput,
            String departmentInput,
            String categoryInput,
            String productTypeInput,
            BigDecimal priceInput
    ) {
        String normalizedColorway = normalizeColorway(colorwayInput);
        ProductColorwayDetail target = product.getColorwayDetails().stream()
                .filter(entry -> normalizedColorway.equals(normalizeColorway(entry.getColorway())))
                .findFirst()
                .orElse(null);
        if (target == null) {
            target = new ProductColorwayDetail();
            target.setProduct(product);
            product.getColorwayDetails().add(target);
        }
        target.setColorway(normalizedColorway);
        target.setDescription(trimToNull(descriptionInput));
        target.setDepartment(trimToNull(departmentInput));
        target.setCategory(trimToNull(categoryInput));
        target.setProductType(trimToNull(productTypeInput));
        target.setPrice(normalizePrice(priceInput));
        target.setUpdatedAt(Instant.now());
    }

    private String findReplacementMainColor(Product product) {
        LinkedHashSet<String> colorways = new LinkedHashSet<>();
        product.getStocks().stream()
                .map(ProductStock::getColorway)
                .map(this::normalizeColorway)
                .forEach(colorways::add);
        product.getColorwayImages().stream()
                .map(ProductColorwayImage::getColorway)
                .map(this::normalizeColorway)
                .forEach(colorways::add);
        product.getColorwayDetails().stream()
                .map(ProductColorwayDetail::getColorway)
                .map(this::normalizeColorway)
                .forEach(colorways::add);
        return colorways.stream().findFirst().orElse(null);
    }

    private String findReplacementImageUrl(Product product) {
        return product.getColorwayImages().stream()
                .map(ProductColorwayImage::getImageUrl)
                .map(this::trimToNull)
                .filter(value -> value != null)
                .findFirst()
                .orElse(null);
    }

    private String normalizeColorway(String value) {
        String normalized = trimToNull(value);
        if (normalized == null || "DEFAULT".equalsIgnoreCase(normalized)) {
            return "DEFAULT";
        }
        return ColorwayStandard.normalizeAndValidate(normalized);
    }

    private Sort resolveCatalogSort(String sort) {
        String normalizedSort = trimToNull(sort);
        if (isViewsDescSort(normalizedSort)) {
            return Sort.unsorted();
        }
        if ("BRAND_DESC".equalsIgnoreCase(normalizedSort)) {
            return Sort.by(Sort.Order.desc("brand"), Sort.Order.asc("name"), Sort.Order.asc("id"));
        }
        if ("NAME_ASC".equalsIgnoreCase(normalizedSort)) {
            return Sort.by(Sort.Order.asc("name"), Sort.Order.asc("id"));
        }
        if ("NAME_DESC".equalsIgnoreCase(normalizedSort)) {
            return Sort.by(Sort.Order.desc("name"), Sort.Order.asc("id"));
        }
        return Sort.by(Sort.Order.asc("brand"), Sort.Order.asc("name"), Sort.Order.asc("id"));
    }

    private boolean isViewsDescSort(String sort) {
        return "VIEWS_DESC".equalsIgnoreCase(trimToNull(sort));
    }

    private String buildSearchPattern(String value) {
        String normalized = trimToNull(value);
        if (normalized == null) {
            return null;
        }
        return "%" + normalized.toLowerCase(Locale.ROOT) + "%";
    }

    private String normalizeStockFilter(String stock) {
        String normalized = trimToNull(stock);
        if (normalized == null) {
            return null;
        }
        String upper = normalized.toUpperCase(Locale.ROOT);
        if ("IN_STOCK".equals(upper) || "LOW_STOCK".equals(upper) || "OUT_OF_STOCK".equals(upper)) {
            return upper;
        }
        return null;
    }

    private String normalizeLower(String value) {
        String normalized = trimToNull(value);
        return normalized == null ? null : normalized.toLowerCase(Locale.ROOT);
    }

    private String normalizeUpper(String value) {
        String normalized = trimToNull(value);
        return normalized == null ? null : normalized.toUpperCase(Locale.ROOT);
    }

    private Map<Long, Long> mapViewCountByProductId(List<Product> products) {
        List<Long> productIds = new ArrayList<>();
        products.forEach(product -> {
            if (product.getId() != null) {
                productIds.add(product.getId());
            }
        });
        if (productIds.isEmpty()) {
            return Collections.emptyMap();
        }

        Map<Long, Long> byProductId = new HashMap<>();
        productViewSessionRepository.countViewsByProductIds(productIds).forEach(row ->
                byProductId.put(row.getProductId(), row.getViewCount() == null ? 0L : row.getViewCount())
        );
        return byProductId;
    }

    private Map<Long, Integer> mapRecentReservationSoldByStockId(List<Product> products) {
        List<Long> stockIds = new ArrayList<>();
        products.forEach(product -> product.getStocks().forEach(stock -> {
            if (stock.getId() != null) {
                stockIds.add(stock.getId());
            }
        }));
        if (stockIds.isEmpty()) {
            return Collections.emptyMap();
        }

        Map<Long, Integer> byStockId = new HashMap<>();
        stockMovementRepository.findRecentReservationSoldByStockIds(stockIds).forEach(row -> {
            Long stockId = row.getProductStockId();
            if (stockId == null) {
                return;
            }
            long soldQuantity = row.getSoldQuantity() == null ? 0L : row.getSoldQuantity();
            byStockId.put(stockId, (int) Math.max(0L, soldQuantity));
        });
        return byStockId;
    }

    private List<Promotion> loadVisibleSalePromotions() {
        Instant now = Instant.now();
        return promotionRepository.findAllByActiveTrue().stream()
                .filter(PromotionTargetingSupport::isSalePromotion)
                .filter(promotion -> PromotionTargetingSupport.isVisibleOnSalePage(promotion, now))
                .toList();
    }

    private PublicCatalogProductResponse toCatalogResponse(
            Product product,
            Long viewCount,
            List<Promotion> activeSalePromotions
    ) {
        String primaryColorway = resolvePrimaryColorway(product);
        Map<String, String> colorwayImages = mapColorwayImages(product);
        Map<String, ColorwayDetailsResponse> colorwayDetails = mapColorwayDetails(product, true);
        LinkedHashSet<String> catalogColorways = new LinkedHashSet<>();
        product.getStocks().forEach(stock -> catalogColorways.add(normalizeColorway(stock.getColorway())));
        product.getColorwayImages().forEach(entry -> catalogColorways.add(normalizeColorway(entry.getColorway())));
        product.getColorwayDetails().forEach(entry -> catalogColorways.add(normalizeColorway(entry.getColorway())));
        catalogColorways.add(primaryColorway);
        String imageUrl = colorwayImages.get(primaryColorway);
        if (imageUrl == null) {
            imageUrl = trimToNull(product.getImageUrl());
        }

        Map<String, PriceRange> ranges = buildPriceRangesByColorway(product, true);
        Set<String> colorwaysWithAvailableStock = collectColorwaysWithAvailableStock(product);
        boolean hasStock = !colorwaysWithAvailableStock.isEmpty();
        PriceRange primaryRange = ranges.get(primaryColorway);
        BigDecimal minPrice = primaryRange == null ? null : primaryRange.min();
        BigDecimal maxPrice = primaryRange == null ? null : primaryRange.max();
        if (minPrice == null || maxPrice == null) {
            for (PriceRange range : ranges.values()) {
                if (range == null) {
                    continue;
                }
                if (range.min() != null) {
                    minPrice = minPrice == null ? range.min() : minPrice.min(range.min());
                }
                if (range.max() != null) {
                    maxPrice = maxPrice == null ? range.max() : maxPrice.max(range.max());
                }
            }
        }

        List<SalePromotionBadgeResponse> salePromotions = toSalePromotionBadges(product, activeSalePromotions);

        return new PublicCatalogProductResponse(
                product.getId(),
                product.getName(),
                product.getBrand(),
                product.getDescription(),
                product.getMainColor(),
                product.getDepartment(),
                product.getCategory(),
                product.getProductType(),
                imageUrl,
                colorwayImages,
                colorwayDetails,
                new ArrayList<>(catalogColorways),
                primaryColorway,
                minPrice,
                maxPrice,
                hasStock,
                viewCount == null ? 0L : viewCount,
                salePromotions
        );
    }

    private String resolvePrimaryColorway(Product product) {
        String mainColor = trimToNull(product.getMainColor());
        if (mainColor != null) {
            return normalizeColorway(mainColor);
        }

        String fromImages = product.getColorwayImages().stream()
                .map(ProductColorwayImage::getColorway)
                .map(this::trimToNull)
                .filter(value -> value != null)
                .findFirst()
                .orElse(null);
        if (fromImages != null) {
            return normalizeColorway(fromImages);
        }

        String fromStocks = product.getStocks().stream()
                .map(ProductStock::getColorway)
                .map(this::trimToNull)
                .filter(value -> value != null)
                .findFirst()
                .orElse(null);
        if (fromStocks != null) {
            return normalizeColorway(fromStocks);
        }
        return "DEFAULT";
    }

    private PublicProductResponse toPublicResponse(
            Product product,
            Long viewCount,
            List<Promotion> activeSalePromotions,
            Map<Long, Integer> recentSoldByStockId
    ) {
        List<SizeStockResponse> stocks = product.getStocks().stream()
                .sorted(UsSizeStandard.stockComparator())
                .map(stock -> new SizeStockResponse(
                        stock.getColorway(),
                        stock.getSizeLabel(),
                        stock.getSizeGroup(),
                        stock.getQuantity(),
                        recentSoldByStockId.getOrDefault(stock.getId(), 0),
                        toResponsePrice(stock.getPrice(), stock.getMarkup(), true),
                        stock.getMarkup(),
                        trimToNull(stock.getSupplier())
                ))
                .toList();
        List<SalePromotionBadgeResponse> salePromotions = toSalePromotionBadges(product, activeSalePromotions);
        return new PublicProductResponse(
                product.getId(),
                product.getName(),
                product.getBrand(),
                product.getDescription(),
                product.getMainColor(),
                product.getDepartment(),
                product.getCategory(),
                product.getProductType(),
                product.getImageUrl(),
                toResponsePrice(product.getPrice(), null, true),
                mapColorwayImages(product),
                mapColorwayDetails(product, true),
                stocks,
                viewCount == null ? 0L : viewCount,
                salePromotions
        );
    }

    private PublicProductResponse toAdminResponse(Product product) {
        Long viewCount = product.getId() == null ? 0L : productViewSessionRepository.countByProductId(product.getId());
        return toAdminResponse(product, viewCount);
    }

    private PublicProductResponse toAdminResponse(Product product, Long viewCount) {
        List<SizeStockResponse> stocks = product.getStocks().stream()
                .sorted(UsSizeStandard.stockComparator())
                .map(stock -> new SizeStockResponse(
                        stock.getColorway(),
                        stock.getSizeLabel(),
                        stock.getSizeGroup(),
                        stock.getQuantity(),
                        0,
                        stock.getPrice(),
                        stock.getMarkup(),
                        trimToNull(stock.getSupplier())
                ))
                .toList();
        return new PublicProductResponse(
                product.getId(),
                product.getName(),
                product.getBrand(),
                product.getDescription(),
                product.getMainColor(),
                product.getDepartment(),
                product.getCategory(),
                product.getProductType(),
                product.getImageUrl(),
                toResponsePrice(product.getPrice(), null, false),
                mapColorwayImages(product),
                mapColorwayDetails(product, false),
                stocks,
                viewCount == null ? 0L : viewCount,
                Collections.emptyList()
        );
    }

    private List<SalePromotionBadgeResponse> toSalePromotionBadges(Product product, List<Promotion> visibleSalePromotions) {
        if (product == null || visibleSalePromotions == null || visibleSalePromotions.isEmpty()) {
            return Collections.emptyList();
        }
        Instant now = Instant.now();
        return visibleSalePromotions.stream()
                .filter(promotion -> PromotionTargetingSupport.matchesProduct(promotion, product))
                .sorted(Comparator
                        .comparing((Promotion promotion) -> !PromotionTargetingSupport.isActiveNow(promotion, now))
                        .thenComparing(promotion -> promotion.getStartsAt() == null ? Instant.MIN : promotion.getStartsAt())
                        .thenComparing(promotion -> promotion.getCreatedAt() == null ? Instant.MIN : promotion.getCreatedAt()))
                .map(promotion -> new SalePromotionBadgeResponse(
                        promotion.getId(),
                        promotion.getCode(),
                        promotion.getName(),
                        promotion.getDiscountType().name(),
                        promotion.getDiscountValue(),
                        promotion.getMinOrderAmount(),
                        promotion.getMaxDiscountAmount(),
                        promotion.isBuyOneTakeOne(),
                        promotion.getStartsAt(),
                        promotion.getEndsAt(),
                        PromotionTargetingSupport.isActiveNow(promotion, now)
                ))
                .toList();
    }

    private Map<String, String> mapColorwayImages(Product product) {
        Map<String, String> values = new LinkedHashMap<>();
        product.getColorwayImages().forEach(entry -> {
            if (entry.getColorway() == null || entry.getImageUrl() == null) {
                return;
            }
            values.put(normalizeColorway(entry.getColorway()), entry.getImageUrl());
        });
        return values;
    }

    private Map<String, ColorwayDetailsResponse> mapColorwayDetails(Product product, boolean forPublicView) {
        Map<String, ColorwayDetailsResponse> values = new LinkedHashMap<>();
        Map<String, PriceRange> priceRangesByColorway = buildPriceRangesByColorway(product, forPublicView);
        Set<String> colorwaysWithAvailableStock = collectColorwaysWithAvailableStock(product);
        product.getStocks().forEach(stock -> values.putIfAbsent(
                normalizeColorway(stock.getColorway()),
                fallbackColorwayDetails(product, stock.getColorway(), priceRangesByColorway, colorwaysWithAvailableStock, forPublicView)
        ));
        product.getColorwayImages().forEach(entry -> values.putIfAbsent(
                normalizeColorway(entry.getColorway()),
                fallbackColorwayDetails(product, entry.getColorway(), priceRangesByColorway, colorwaysWithAvailableStock, forPublicView)
        ));
        String normalizedMainColor = normalizeColorway(product.getMainColor());
        values.putIfAbsent(
                normalizedMainColor,
                fallbackColorwayDetails(product, normalizedMainColor, priceRangesByColorway, colorwaysWithAvailableStock, forPublicView)
        );

        product.getColorwayDetails().forEach(entry -> {
            if (entry.getColorway() == null) {
                return;
            }
            String normalizedColorway = normalizeColorway(entry.getColorway());
            PriceRange range = priceRangesByColorway.get(normalizedColorway);
            values.put(
                    normalizedColorway,
                    new ColorwayDetailsResponse(
                            firstNonBlank(entry.getDescription(), product.getDescription()),
                            firstNonBlank(entry.getDepartment(), product.getDepartment()),
                            firstNonBlank(entry.getCategory(), product.getCategory()),
                            firstNonBlank(entry.getProductType(), product.getProductType()),
                            toResponsePrice(
                                    entry.getPrice() != null ? entry.getPrice() : resolveColorwayBasePrice(product, normalizedColorway),
                                    null,
                                    forPublicView
                            ),
                            range == null ? null : range.min(),
                            range == null ? null : range.max(),
                            colorwaysWithAvailableStock.contains(normalizedColorway)
                    )
            );
        });
        return values;
    }

    private ColorwayDetailsResponse fallbackColorwayDetails(
            Product product,
            String colorway,
            Map<String, PriceRange> priceRangesByColorway,
            Set<String> colorwaysWithAvailableStock,
            boolean forPublicView
    ) {
        String normalizedColorway = normalizeColorway(colorway);
        PriceRange range = priceRangesByColorway.get(normalizedColorway);
        return new ColorwayDetailsResponse(
                product.getDescription(),
                product.getDepartment(),
                product.getCategory(),
                product.getProductType(),
                toResponsePrice(resolveColorwayBasePrice(product, normalizedColorway), null, forPublicView),
                range == null ? null : range.min(),
                range == null ? null : range.max(),
                colorwaysWithAvailableStock.contains(normalizedColorway)
        );
    }

    private Set<String> collectColorwaysWithAvailableStock(Product product) {
        return product.getStocks().stream()
                .filter(stock -> stock.getQuantity() > 0)
                .map(ProductStock::getColorway)
                .map(this::normalizeColorway)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private BigDecimal toResponsePrice(BigDecimal supplierPrice, BigDecimal markup, boolean forPublicView) {
        if (!forPublicView) {
            return supplierPrice;
        }
        return PricingPolicy.toCustomerPrice(supplierPrice, normalizeMarkup(markup));
    }

    private Map<String, PriceRange> buildPriceRangesByColorway(Product product, boolean forPublicView) {
        Map<String, BigDecimal> minByColorway = new LinkedHashMap<>();
        Map<String, BigDecimal> maxByColorway = new LinkedHashMap<>();
        Set<String> colorwaysWithStockPrice = new LinkedHashSet<>();

        product.getStocks().forEach(stock -> {
            String colorway = normalizeColorway(stock.getColorway());
            boolean shouldUseStockPrice = hasPositivePrice(stock.getPrice())
                    && (!forPublicView || stock.getQuantity() > 0);
            if (shouldUseStockPrice) {
                colorwaysWithStockPrice.add(colorway);
                mergePriceRange(
                        minByColorway,
                        maxByColorway,
                        colorway,
                        toResponsePrice(stock.getPrice(), stock.getMarkup(), forPublicView)
                );
            }
        });

        product.getColorwayDetails().forEach(detail -> {
            String colorway = normalizeColorway(detail.getColorway());
            if (colorwaysWithStockPrice.contains(colorway)) {
                return;
            }
            mergePriceRange(
                    minByColorway,
                    maxByColorway,
                    colorway,
                    toResponsePrice(detail.getPrice(), null, forPublicView)
            );
        });

        LinkedHashSet<String> knownColorways = new LinkedHashSet<>();
        product.getStocks().stream().map(ProductStock::getColorway).forEach(knownColorways::add);
        product.getColorwayImages().stream().map(ProductColorwayImage::getColorway).forEach(knownColorways::add);
        product.getColorwayDetails().stream().map(ProductColorwayDetail::getColorway).forEach(knownColorways::add);
        knownColorways.add(product.getMainColor());

        knownColorways.stream()
                .map(this::normalizeColorway)
                .forEach(colorway -> {
                    if (minByColorway.containsKey(colorway)) {
                        return;
                    }
                    BigDecimal fallbackPrice = resolveColorwayBasePrice(product, colorway);
                    mergePriceRange(
                            minByColorway,
                            maxByColorway,
                            colorway,
                            toResponsePrice(fallbackPrice, null, forPublicView)
                    );
                });

        Map<String, PriceRange> ranges = new LinkedHashMap<>();
        minByColorway.forEach((colorway, min) -> ranges.put(colorway, new PriceRange(min, maxByColorway.get(colorway))));
        return ranges;
    }

    private boolean hasPositivePrice(BigDecimal value) {
        return value != null && value.compareTo(BigDecimal.ZERO) > 0;
    }

    private void mergePriceRange(
            Map<String, BigDecimal> minByColorway,
            Map<String, BigDecimal> maxByColorway,
            String colorway,
            BigDecimal candidate
    ) {
        if (candidate == null || candidate.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }
        minByColorway.merge(colorway, candidate, BigDecimal::min);
        maxByColorway.merge(colorway, candidate, BigDecimal::max);
    }

    private BigDecimal resolveColorwayBasePrice(Product product, String colorway) {
        String normalizedColorway = normalizeColorway(colorway);
        BigDecimal exactPrice = product.getColorwayDetails().stream()
                .filter(entry -> normalizedColorway.equals(normalizeColorway(entry.getColorway())))
                .map(ProductColorwayDetail::getPrice)
                .filter(value -> value != null)
                .findFirst()
                .orElse(null);
        if (exactPrice != null) {
            return exactPrice;
        }
        BigDecimal defaultPrice = product.getColorwayDetails().stream()
                .filter(entry -> "DEFAULT".equals(normalizeColorway(entry.getColorway())))
                .map(ProductColorwayDetail::getPrice)
                .filter(value -> value != null)
                .findFirst()
                .orElse(null);
        return defaultPrice != null ? defaultPrice : product.getPrice();
    }


    private StockSizeGroup resolveStockSizeGroup(Product product, String normalizedColorway, String requestedGroup) {
        return StockSizeGroup.forDepartment(resolveDepartmentForColorway(product, normalizedColorway), requestedGroup);
    }

    private String resolveDepartmentForColorway(Product product, String normalizedColorway) {
        String fallbackDepartment = trimToNull(product.getDepartment());
        String exactDepartment = product.getColorwayDetails().stream()
                .filter(entry -> normalizedColorway.equals(normalizeColorway(entry.getColorway())))
                .map(ProductColorwayDetail::getDepartment)
                .map(this::trimToNull)
                .filter(value -> value != null)
                .findFirst()
                .orElse(null);
        if (exactDepartment != null) {
            return exactDepartment;
        }
        return product.getColorwayDetails().stream()
                .filter(entry -> "DEFAULT".equals(normalizeColorway(entry.getColorway())))
                .map(ProductColorwayDetail::getDepartment)
                .map(this::trimToNull)
                .filter(value -> value != null)
                .findFirst()
                .orElse(fallbackDepartment);
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private BigDecimal normalizePrice(BigDecimal value) {
        if (value == null) {
            return null;
        }
        BigDecimal normalized = value.setScale(2, RoundingMode.HALF_UP);
        if (normalized.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Price must be 0 or higher.");
        }
        return normalized;
    }

    private BigDecimal normalizeMarkup(BigDecimal value) {
        if (value == null) {
            return null;
        }
        BigDecimal normalized = value.setScale(2, RoundingMode.HALF_UP);
        if (normalized.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Markup must be 0 or higher.");
        }
        return normalized;
    }

    private String firstNonBlank(String primary, String fallback) {
        String normalizedPrimary = trimToNull(primary);
        return normalizedPrimary != null ? normalizedPrimary : trimToNull(fallback);
    }

    private ProductStock resolveStockForAdjustment(
            Product product,
            Long productId,
            String normalizedColorway,
            String normalizedSize,
            String sizeGroup,
            List<ProductStock> matchingStocks,
            String normalizedSupplier,
            String referenceSupplier,
            boolean noSupplierReference,
            int quantityChange
    ) {
        if (quantityChange > 0) {
            return matchingStocks.stream()
                    .filter(stock -> supplierMatches(stock.getSupplier(), normalizedSupplier))
                    .findFirst()
                    .orElseGet(() -> matchingStocks.stream()
                            .filter(stock -> stock.getSupplier() == null && stock.getQuantity() == 0)
                            .findFirst()
                            .orElseGet(() -> createStock(product, normalizedColorway, normalizedSize, sizeGroup, normalizedSupplier)));
        }

        if (noSupplierReference) {
            List<ProductStock> noSupplierStocks = matchingStocks.stream()
                    .filter(stock -> trimToNull(stock.getSupplier()) == null)
                    .toList();
            if (noSupplierStocks.size() == 1) {
                return noSupplierStocks.getFirst();
            }
            if (noSupplierStocks.isEmpty()) {
                throw new IllegalArgumentException("Selected supplier batch was not found for this size.");
            }
            // When resetting (quantityChange < 0) with multiple no-supplier batches,
            // select the one with the highest quantity (most content to reset)
            if (quantityChange < 0) {
                return noSupplierStocks.stream()
                        .max((a, b) -> Integer.compare(a.getQuantity(), b.getQuantity()))
                        .orElseThrow(() -> new IllegalArgumentException("No stock batches found for this size."));
            }
            throw new IllegalArgumentException("Multiple no-supplier batches found for this size. Please update one supplier batch first.");
        }

        if (referenceSupplier != null) {
            return matchingStocks.stream()
                    .filter(stock -> supplierMatches(stock.getSupplier(), referenceSupplier))
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Selected supplier batch was not found for this size."));
        }

        if (matchingStocks.size() == 1) {
            return matchingStocks.getFirst();
        }

        if (normalizedSupplier != null) {
            return matchingStocks.stream()
                    .filter(stock -> supplierMatches(stock.getSupplier(), normalizedSupplier))
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Selected supplier batch was not found for this size."));
        }

        if (matchingStocks.isEmpty()) {
            return createStock(product, normalizedColorway, normalizedSize, sizeGroup, null);
        }

        throw new IllegalArgumentException("Select a supplier from the dropdown first for sizes with multiple suppliers.");
    }

    private ProductStock createStock(
            Product product,
            String normalizedColorway,
            String normalizedSize,
            String sizeGroup,
            String supplier
    ) {
        ProductStock createdStock = new ProductStock();
        createdStock.setProduct(product);
        createdStock.setColorway(normalizedColorway);
        createdStock.setSizeLabel(normalizedSize);
        createdStock.setSizeGroup(sizeGroup);
        createdStock.setQuantity(0);
        createdStock.setPrice(resolveColorwayBasePrice(product, normalizedColorway));
        createdStock.setSupplier(supplier);
        return createdStock;
    }

    private boolean supplierMatches(String currentSupplier, String requestedSupplier) {
        return trimToNull(currentSupplier) == null
                ? trimToNull(requestedSupplier) == null
                : currentSupplier.equals(trimToNull(requestedSupplier));
    }

    private void initializeDefaultStocks(Product product) {
        String initialColorway = trimToNull(product.getMainColor());
        String normalizedColorway = initialColorway == null
                ? "DEFAULT"
                : ColorwayStandard.normalizeAndValidate(initialColorway);
        StockSizeGroup defaultGroup = resolveStockSizeGroup(product, normalizedColorway, "MEN");
        for (String size : UsSizeStandard.US_SIZES) {
            if (productStockRepository.findByProductIdAndColorwayAndSizeLabelAndSizeGroupAndSupplier(
                    product.getId(),
                    normalizedColorway,
                    size,
                    defaultGroup.name(),
                    null
            ).isPresent()) {
                continue;
            }
            ProductStock stock = new ProductStock();
            stock.setProduct(product);
            stock.setColorway(normalizedColorway);
            stock.setSizeLabel(size);
            stock.setSizeGroup(defaultGroup.name());
            stock.setQuantity(0);
            stock.setPrice(resolveColorwayBasePrice(product, normalizedColorway));
            stock.setUpdatedAt(Instant.now());
            productStockRepository.save(stock);
        }
    }

    @Transactional
    public PublicProductResponse quickEditProduct(Long productId, com.solereax.inventory.inventory.dto.AdminQuickEditProductRequest request) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new NotFoundException("Product not found: " + productId));
        
        // Update name and brand
        if (request.name() != null) {
            product.setName(request.name().trim());
        }
        if (request.brand() != null) {
            product.setBrand(trimToNull(request.brand()));
        }
        product.setUpdatedAt(Instant.now());
        
        // Handle colorway rename if requested
        String oldColorway = trimToNull(request.oldColorway());
        String newColorway = trimToNull(request.newColorway());
        if (oldColorway != null && newColorway != null && !oldColorway.equals(newColorway)) {
            renameProductColorway(product, oldColorway, newColorway);
        }
        
        Product saved = productRepository.save(product);
        return toAdminResponse(saved);
    }

    private void renameProductColorway(Product product, String oldColorway, String newColorway) {
        String normalizedOld = normalizeColorway(oldColorway);
        String normalizedNew = normalizeColorway(newColorway);
        
        if (normalizedOld.equals(normalizedNew)) {
            return;
        }
        
        // Rename stocks
        for (ProductStock stock : product.getStocks()) {
            if (normalizedOld.equals(stock.getColorway())) {
                stock.setColorway(normalizedNew);
                stock.setUpdatedAt(Instant.now());
            }
        }
        
        // Rename colorway images
        for (ProductColorwayImage image : product.getColorwayImages()) {
            if (normalizedOld.equals(image.getColorway())) {
                image.setColorway(normalizedNew);
                image.setUpdatedAt(Instant.now());
            }
        }
        
        // Rename colorway details
        for (ProductColorwayDetail detail : product.getColorwayDetails()) {
            if (normalizedOld.equals(normalizeColorway(detail.getColorway()))) {
                detail.setColorway(normalizedNew);
                detail.setUpdatedAt(Instant.now());
            }
        }
        
        // If main color was the old colorway, update it
        if (normalizedOld.equals(normalizeColorway(product.getMainColor()))) {
            product.setMainColor(normalizedNew);
        }
    }

    private record PriceRange(BigDecimal min, BigDecimal max) {
    }
}
