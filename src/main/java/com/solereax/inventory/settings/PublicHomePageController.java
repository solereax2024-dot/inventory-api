package com.solereax.inventory.settings;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/public/homepage")
public class PublicHomePageController {
    private final HomePageSettingsService homePageSettingsService;

    public PublicHomePageController(HomePageSettingsService homePageSettingsService) {
        this.homePageSettingsService = homePageSettingsService;
    }

    @GetMapping
    public ResponseEntity<HomePageSettingsResponse> getHomepage() {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(homePageSettingsService.getSettings());
    }
}
