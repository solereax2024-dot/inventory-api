package com.solereax.inventory.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.solereax.inventory.inventory.ColorwayStandard;
import com.solereax.inventory.inventory.Product;
import com.solereax.inventory.inventory.ProductColorwayDetail;
import com.solereax.inventory.inventory.ProductColorwayImage;
import com.solereax.inventory.inventory.ProductRepository;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ReservationSharePreviewController {
    private static final String DEFAULT_SHARE_DESCRIPTION = "Reserve authentic sneakers from top brands with updated colorways and size availability.";
    private static final String DEFAULT_PREVIEW_IMAGE = "/logo.png";
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final MediaType HTML_UTF8 = new MediaType("text", "html", StandardCharsets.UTF_8);

    private final ProductRepository productRepository;
    private final String publicBaseUrl;

    public ReservationSharePreviewController(
            ProductRepository productRepository,
            @Value("${app.site.public-url:https://solereax.com}") String publicBaseUrl
    ) {
        this.productRepository = productRepository;
        URI uri = URI.create(publicBaseUrl.trim());
        if (!("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))
                || uri.getHost() == null || uri.getUserInfo() != null || uri.getQuery() != null
                || uri.getFragment() != null || (uri.getPath() != null && !uri.getPath().isEmpty() && !"/".equals(uri.getPath()))) {
            throw new IllegalArgumentException("app.site.public-url must be an HTTP(S) origin");
        }
        this.publicBaseUrl = publicBaseUrl.trim().replaceAll("/+$", "");
    }

    @GetMapping(value = {"/reserve/{productId}", "/reserve/{productId}/"}, produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> reservationPage(
            @PathVariable Long productId,
            @RequestParam(value = "colorway", required = false) String colorway
    ) throws IOException {
        String html = readSpaIndex();

        Optional<Product> productOpt = productRepository.findActiveByIdWithColorwayImages(productId);
        if (productOpt.isEmpty()) {
            return ResponseEntity.status(404).header("X-Robots-Tag", "noindex").contentType(HTML_UTF8).body(html);
        }

        Product product = productOpt.get();
        String selectedColorway = normalizeColorway(colorway);
        String title = buildTitle(product);
        String descriptionColorway = selectedColorway != null ? selectedColorway : normalizeColorway(product.getMainColor());
        String description = buildDescription(product, descriptionColorway);
        String canonicalUrl = publicBaseUrl + "/reserve/" + productId;
        String shareUrl = selectedColorway == null ? canonicalUrl
                : canonicalUrl + "?colorway=" + URLEncoder.encode(selectedColorway, StandardCharsets.UTF_8);
        String imagePath = resolveImageUrl(product, selectedColorway);
        String imageUrl = toAbsoluteUrl(imagePath);

        String updated = html;
        updated = replaceTag(updated, "<title>Sole Reax PH | Official Site</title>", "<title>" + escapeHtml(title) + "</title>");
        updated = replaceMetaContent(updated, "name", "description", description);
        updated = replaceLinkHref(updated, "canonical", canonicalUrl);

        updated = replaceMetaContent(updated, "property", "og:type", "product");
        updated = replaceMetaContent(updated, "property", "og:title", title);
        updated = replaceMetaContent(updated, "property", "og:description", description);
        updated = replaceMetaContent(updated, "property", "og:url", shareUrl);
        updated = replaceMetaContent(updated, "property", "og:image", imageUrl);
        updated = removeMeta(updated, "og:image:width");
        updated = removeMeta(updated, "og:image:height");
        updated = removeMeta(updated, "og:image:type");
        updated = replaceMetaContent(updated, "name", "twitter:title", title);
        updated = replaceMetaContent(updated, "name", "twitter:description", description);
        updated = replaceMetaContent(updated, "name", "twitter:image", imageUrl);
        updated = addProductJsonLd(updated, product, description, canonicalUrl, imageUrl, !DEFAULT_PREVIEW_IMAGE.equals(imagePath));

        return ResponseEntity.ok().contentType(HTML_UTF8).body(updated);
    }

    private String readSpaIndex() throws IOException {
        ClassPathResource resource = new ClassPathResource("static/index.html");
        try (InputStream in = resource.getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private String buildTitle(Product product) {
        String name = safe(product.getName());
        String brand = safe(product.getBrand());
        if (!brand.isBlank()) {
            return name + " - " + brand + " | Sole Reax PH";
        }
        return name + " | Sole Reax PH";
    }

    private String buildDescription(Product product, String selectedColorway) {
        String description = "";
        if (selectedColorway != null) {
            for (ProductColorwayDetail detail : product.getColorwayDetails()) {
                if (selectedColorway.equals(normalizeColorway(detail.getColorway()))) {
                    description = safe(detail.getDescription());
                    break;
                }
            }
        }
        if (description.isBlank()) description = safe(product.getDescription());
        if (!description.isBlank()) {
            return description.replaceAll("\\s+", " ");
        }
        String brand = safe(product.getBrand());
        String name = safe(product.getName());
        if (!brand.isBlank()) {
            return "Reserve " + name + " by " + brand + " on Sole Reax PH.";
        }
        if (!name.isBlank()) return "Reserve " + name + " on Sole Reax PH.";
        return DEFAULT_SHARE_DESCRIPTION;
    }

    private String resolveImageUrl(Product product, String selectedColorway) {
        String preferredColorway = selectedColorway != null ? selectedColorway : normalizeColorway(product.getMainColor());
        if (preferredColorway != null) {
            for (ProductColorwayImage entry : product.getColorwayImages()) {
                String normalized = normalizeColorway(entry.getColorway());
                if (preferredColorway.equals(normalized) && isUsableImage(entry.getImageUrl())) {
                    return safe(entry.getImageUrl());
                }
            }
        }

        if (selectedColorway != null) {
            return isUsableImage(product.getImageUrl()) ? safe(product.getImageUrl()) : DEFAULT_PREVIEW_IMAGE;
        }

        String defaultColorway = "DEFAULT";
        for (ProductColorwayImage entry : product.getColorwayImages()) {
            if (defaultColorway.equals(normalizeColorway(entry.getColorway())) && isUsableImage(entry.getImageUrl())) {
                return safe(entry.getImageUrl());
            }
        }

        String productImage = safe(product.getImageUrl());
        if (isUsableImage(productImage)) {
            return productImage;
        }

        for (ProductColorwayImage entry : product.getColorwayImages()) {
            if (isUsableImage(entry.getImageUrl())) return safe(entry.getImageUrl());
        }

        return DEFAULT_PREVIEW_IMAGE;
    }

    private boolean isUsableImage(String value) {
        String image = safe(value);
        if (image.isBlank() || image.contains("via.placeholder") || image.startsWith("//")) return false;
        try {
            URI uri = URI.create(image);
            return uri.isAbsolute()
                    ? ("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme())) && uri.getHost() != null
                    : !image.startsWith("\\") && uri.getRawAuthority() == null;
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    private String toAbsoluteUrl(String value) {
        if (!isUsableImage(value)) return publicBaseUrl + DEFAULT_PREVIEW_IMAGE;
        URI uri = URI.create(value);
        return uri.isAbsolute() ? value : publicBaseUrl + (value.startsWith("/") ? value : "/" + value);
    }

    private String normalizeColorway(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return null;
        }
        if ("DEFAULT".equalsIgnoreCase(raw)) {
            return "DEFAULT";
        }
        try {
            return ColorwayStandard.normalizeAndValidate(raw);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private String replaceMetaContent(String html, String attr, String attrValue, String content) {
        String regex = "(<meta\\s+[^>]*" + Pattern.quote(attr) + "=\\\"" + Pattern.quote(attrValue)
                + "\\\"[^>]*content=\\\")([^\\\"]*)(\\\"[^>]*>)";
        Matcher matcher = Pattern.compile(regex).matcher(html);
        if (!matcher.find()) {
            return html;
        }
        String replacement = matcher.group(1) + escapeHtml(content) + matcher.group(3);
        return matcher.replaceFirst(Matcher.quoteReplacement(replacement));
    }

    private String replaceLinkHref(String html, String relValue, String href) {
        String regex = "(<link\\s+[^>]*rel=\\\"" + Pattern.quote(relValue) + "\\\"[^>]*href=\\\")([^\\\"]*)(\\\"[^>]*>)";
        Matcher matcher = Pattern.compile(regex).matcher(html);
        if (!matcher.find()) {
            return html;
        }
        String replacement = matcher.group(1) + escapeHtml(href) + matcher.group(3);
        return matcher.replaceFirst(Matcher.quoteReplacement(replacement));
    }

    private String removeMeta(String html, String property) {
        String regex = "\\s*<meta\\s+[^>]*property=\"" + Pattern.quote(property) + "\"[^>]*>";
        return html.replaceFirst(regex, "");
    }

    private String addProductJsonLd(String html, Product product, String description, String url, String image, boolean hasProductImage) throws IOException {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("@context", "https://schema.org");
        data.put("@type", "Product");
        data.put("name", safe(product.getName()));
        data.put("description", description);
        data.put("url", url);
        if (!safe(product.getBrand()).isBlank()) data.put("brand", Map.of("@type", "Brand", "name", safe(product.getBrand())));
        if (hasProductImage) data.put("image", image);
        String json = JSON.writeValueAsString(data).replace("<", "\\u003c").replace(">", "\\u003e")
                .replace("&", "\\u0026").replace("\u2028", "\\u2028").replace("\u2029", "\\u2029");
        String imageAlt = hasProductImage ? product.getName() : "Sole Reax PH logo";
        String tags = "<meta property=\"og:image:alt\" content=\"" + escapeHtml(imageAlt) + "\" />\n"
                + "<script type=\"application/ld+json\">" + json + "</script>\n";
        return html.replace("</head>", tags + "</head>");
    }

    private String replaceTag(String html, String original, String replacement) {
        return html.contains(original) ? html.replace(original, replacement) : html;
    }

    private String safe(String value) {
        return value == null ? "" : value.trim();
    }

    private String escapeHtml(String value) {
        return safe(value)
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

}

