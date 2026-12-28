package com.solereax.inventory.settings;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "home_page_settings")
public class HomePageSettings {
    @Id
    private Short id = 1;

    @Column(name = "hero_title", nullable = false, length = 180)
    private String heroTitle = "";

    @Column(name = "hero_subtitle", nullable = false, length = 500)
    private String heroSubtitle = "";

    @Column(name = "hero_image_url", nullable = false, length = 500)
    private String heroImageUrl = "";

    @Column(name = "hero_image_urls", nullable = false, columnDefinition = "text")
    private String heroImageUrls = "";

    @Column(name = "mobile_hero_image_urls", nullable = false, columnDefinition = "text")
    private String mobileHeroImageUrls = "";

    @Column(name = "hero_button_label", nullable = false, length = 80)
    private String heroButtonLabel = "";

    @Column(name = "hero_button_url", nullable = false, length = 300)
    private String heroButtonUrl = "/collections";

    @Column(name = "hero_visible", nullable = false)
    private boolean heroVisible;

    @Column(name = "new_arrivals_title", nullable = false, length = 120)
    private String newArrivalsTitle = "New Arrivals";

    @Column(name = "new_arrival_product_ids", nullable = false, columnDefinition = "text")
    private String newArrivalProductIds = "";

    @Column(name = "new_arrival_product_selections", nullable = false, columnDefinition = "text")
    private String newArrivalProductSelections = "";

    @Column(name = "new_arrivals_visible", nullable = false)
    private boolean newArrivalsVisible = true;

    @Column(name = "featured_title", nullable = false, length = 120)
    private String featuredTitle = "Featured Picks";

    @Column(name = "featured_product_ids", nullable = false, columnDefinition = "text")
    private String featuredProductIds = "";

    @Column(name = "featured_visible", nullable = false)
    private boolean featuredVisible = true;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();
}
