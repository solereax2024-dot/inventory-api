package com.solereax.inventory.promotion;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class ActiveSaleTest {
    private final PromotionRepository repository = mock(PromotionRepository.class);
    private final PromotionService service = new PromotionService(repository);

    @Test
    void reportsActiveSaleAmongOtherPromotions() {
        Promotion sale = sale();
        sale.setStartsAt(Instant.now().minus(1, ChronoUnit.DAYS));
        sale.setEndsAt(Instant.now().plus(1, ChronoUnit.DAYS));
        when(repository.findAllByActiveTrue()).thenReturn(List.of(new Promotion(), sale));

        assertTrue(service.hasActiveSale());
    }

    @Test
    void excludesUpcomingExpiredExhaustedInactiveAndVoucherPromotions() {
        Promotion upcoming = sale();
        upcoming.setStartsAt(Instant.now().plus(1, ChronoUnit.DAYS));
        Promotion expired = sale();
        expired.setEndsAt(Instant.now().minus(1, ChronoUnit.DAYS));
        Promotion exhausted = sale();
        exhausted.setUsageLimit(1);
        exhausted.setUsedCount(1);
        Promotion inactive = sale();
        inactive.setActive(false);
        Promotion voucher = sale();
        voucher.setDescription("[VOUCHER] Discount");
        when(repository.findAllByActiveTrue()).thenReturn(List.of(upcoming, expired, exhausted, inactive, voucher));

        assertFalse(service.hasActiveSale());
    }

    @Test
    void reportsNoSaleWhenThereAreNoPromotions() {
        when(repository.findAllByActiveTrue()).thenReturn(List.of());
        assertFalse(service.hasActiveSale());
    }

    @Test
    void publicEndpointReturnsUncachedStatus() throws Exception {
        when(repository.findAllByActiveTrue()).thenReturn(List.of(sale()));
        MockMvcBuilders.standaloneSetup(new PublicPromotionController(service)).build()
                .perform(get("/api/public/promotions/active-sale"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.active").value(true));
    }

    private Promotion sale() {
        Promotion promotion = new Promotion();
        promotion.setDescription("[SALE] Discount");
        promotion.setActive(true);
        return promotion;
    }
}
