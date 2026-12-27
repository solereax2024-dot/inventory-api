package com.solereax.inventory.web;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.solereax.inventory.inventory.Product;
import com.solereax.inventory.inventory.ProductColorwayDetail;
import com.solereax.inventory.inventory.ProductColorwayImage;
import com.solereax.inventory.inventory.ProductRepository;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class ReservationSharePreviewControllerTest {
    private final ProductRepository repository = mock(ProductRepository.class);
    private final ReservationSharePreviewController controller = new ReservationSharePreviewController(repository, "https://solereax.com/");

    private Product product() {
        Product product = new Product();
        product.setId(42L);
        product.setName("Shoe & Co");
        product.setBrand("Test Brand");
        product.setDescription("Default description");
        product.setMainColor("BLACK");
        ProductColorwayImage image = new ProductColorwayImage();
        image.setColorway("RED/WHITE");
        image.setImageUrl("/uploads/products/red.webp");
        product.getColorwayImages().add(image);
        ProductColorwayDetail detail = new ProductColorwayDetail();
        detail.setColorway("RED/WHITE");
        detail.setDescription("Red & white edition");
        product.getColorwayDetails().add(detail);
        when(repository.findActiveByIdWithColorwayImages(42L)).thenReturn(Optional.of(product));
        return product;
    }

    @Test
    void selectedColorwayUsesSpecificDescriptionAndImageWithoutFalseImageDimensions() throws Exception {
        product();
        String html = MockMvcBuilders.standaloneSetup(controller).build().perform(get("/reserve/42")
                        .param("colorway", "red/white").param("utm_source", "test")
                        .header("Host", "untrusted.example").header("X-Forwarded-Host", "untrusted.example"))
                .andExpect(status().isOk()).andExpect(content().contentTypeCompatibleWith("text/html"))
                .andReturn().getResponse().getContentAsString();
        assertTrue(html.contains("<title>Shoe &amp; Co - Test Brand | Sole Reax PH</title>"));
        assertTrue(html.contains("Red &amp; white edition"));
        assertTrue(html.contains("rel=\"canonical\" href=\"https://solereax.com/reserve/42\""));
        assertTrue(html.contains("property=\"og:url\" content=\"https://solereax.com/reserve/42?colorway=RED%2FWHITE\""));
        assertTrue(html.contains("property=\"og:image\" content=\"https://solereax.com/uploads/products/red.webp\""));
        assertTrue(html.contains("name=\"twitter:image\" content=\"https://solereax.com/uploads/products/red.webp\""));
        assertFalse(html.contains("og:image:width"));
        assertFalse(html.contains("og:image:height"));
        assertFalse(html.contains("og:image:type"));
        assertFalse(html.contains("untrusted.example"));
        assertFalse(html.contains("utm_source"));
        assertTrue(html.contains("\"@type\": \"Organization\""));
        Matcher script = Pattern.compile("<script type=\"application/ld\\+json\">(\\{[^<]*})</script>").matcher(html);
        assertTrue(script.find());
        JsonNode json = new ObjectMapper().readTree(script.group(1));
        assertEquals("Product", json.get("@type").asText());
        assertEquals("Shoe & Co", json.get("name").asText());
        assertEquals("Red & white edition", json.get("description").asText());
        assertEquals("https://solereax.com/uploads/products/red.webp", json.get("image").asText());
    }

    @Test
    void fallsBackToAvailableColorwayImageOrLogoAndRejectsUnsafeUrls() throws Exception {
        Product product = product();
        String html = controller.reservationPage(42L, null).getBody();
        assertTrue(html.contains("https://solereax.com/uploads/products/red.webp"));
        product.getColorwayImages().clear();
        product.setImageUrl("javascript:alert(1)");
        html = controller.reservationPage(42L, null).getBody();
        assertTrue(html.contains("property=\"og:image\" content=\"https://solereax.com/logo.png\""));
        assertTrue(html.contains("property=\"og:image:alt\" content=\"Sole Reax PH logo\""));
        assertFalse(html.contains("javascript:alert"));
        assertFalse(html.contains("\"image\":\"https://solereax.com/logo.png\""));
    }

    @Test
    void unspecifiedColorwayUsesMainColorDescription() throws Exception {
        Product product = product();
        product.setMainColor("RED/WHITE");
        String html = controller.reservationPage(42L, null).getBody();
        assertTrue(html.contains("content=\"Red &amp; white edition\""));
        assertTrue(html.contains("property=\"og:url\" content=\"https://solereax.com/reserve/42\""));
    }

    @Test
    void missingColorwayImageDoesNotUseAnotherColorwaysImage() throws Exception {
        Product product = product();
        String html = controller.reservationPage(42L, "BLACK").getBody();
        assertTrue(html.contains("property=\"og:image\" content=\"https://solereax.com/logo.png\""));
        product.setImageUrl("/uploads/products/main.jpg");
        html = controller.reservationPage(42L, "BLACK").getBody();
        assertTrue(html.contains("property=\"og:image\" content=\"https://solereax.com/uploads/products/main.jpg\""));
    }

    @Test
    void missingBrandAndDescriptionStillProduceProductSpecificDescription() throws Exception {
        Product product = product();
        product.setBrand(null);
        product.setDescription(null);
        String html = controller.reservationPage(42L, "BLACK").getBody();
        assertTrue(html.contains("content=\"Reserve Shoe &amp; Co on Sole Reax PH.\""));
    }

    @Test
    void jsonLdEscapesScriptClosingTagsAndRetainsValidJson() throws Exception {
        Product product = product();
        product.setName("Sneaker </script><script>alert(1)</script>");
        String html = controller.reservationPage(42L, null).getBody();
        assertFalse(html.contains("<script>alert(1)</script>"));
        Matcher script = Pattern.compile("<script type=\"application/ld\\+json\">(\\{[^<]*})</script>").matcher(html);
        assertTrue(script.find());
        assertEquals(product.getName(), new ObjectMapper().readTree(script.group(1)).get("name").asText());
    }

    @Test
    void missingOrInactiveProductsReturnNotFoundAndNoindex() throws Exception {
        when(repository.findActiveByIdWithColorwayImages(99L)).thenReturn(Optional.empty());
        MockMvcBuilders.standaloneSetup(controller).build().perform(get("/reserve/99"))
                .andExpect(status().isNotFound()).andExpect(header().string("X-Robots-Tag", "noindex"));
        verify(repository, never()).findById(anyLong());
    }

    @Test
    void overlongColorwayIsNotUsedInShareUrl() throws Exception {
        product();
        String html = controller.reservationPage(42L, "X".repeat(81)).getBody();
        assertTrue(html.contains("property=\"og:url\" content=\"https://solereax.com/reserve/42\""));
    }

    @Test
    void productNamesAreSentAsUtf8() throws Exception {
        product().setName("Édition 日本");
        String html = MockMvcBuilders.standaloneSetup(controller).build().perform(get("/reserve/42"))
                .andExpect(status().isOk()).andExpect(content().contentType("text/html;charset=UTF-8"))
                .andReturn().getResponse().getContentAsString();
        assertTrue(html.contains("Édition 日本"));
    }
}
