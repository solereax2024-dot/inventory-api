package com.solereax.inventory.settings;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/homepage")
public class AdminHomePageController {
    private final HomePageSettingsService homePageSettingsService;

    public AdminHomePageController(HomePageSettingsService homePageSettingsService) {
        this.homePageSettingsService = homePageSettingsService;
    }

    @GetMapping
    public HomePageSettingsResponse getSettings() {
        return homePageSettingsService.getSettings();
    }

    @PutMapping
    public HomePageSettingsResponse saveSettings(@Valid @RequestBody HomePageSettingsRequest request) {
        return homePageSettingsService.saveSettings(request);
    }
}
