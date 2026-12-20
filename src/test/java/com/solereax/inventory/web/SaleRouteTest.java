package com.solereax.inventory.web;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.mock;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.solereax.inventory.brand.BrandRepository;
import com.solereax.inventory.config.SpaForwardController;
import com.solereax.inventory.inventory.ProductRepository;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class SaleRouteTest {
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(
            new SpaForwardController(),
            new CollectionSharePreviewController(mock(BrandRepository.class), mock(ProductRepository.class))
    ).build();

    @Test
    void directSalePageHasShareMetadata() throws Exception {
        mvc.perform(get("/sale").accept(MediaType.TEXT_HTML)
                        .header("X-Forwarded-Proto", "https")
                        .header("X-Forwarded-Host", "solereax.com"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<title>Sale | Sole Reax PH</title>")))
                .andExpect(content().string(containsString("https://solereax.com/sale")));
    }

    @Test
    void salePageAlsoLoadsWithGenericAcceptHeader() throws Exception {
        mvc.perform(get("/sale/").accept(MediaType.ALL))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML));
    }
}
