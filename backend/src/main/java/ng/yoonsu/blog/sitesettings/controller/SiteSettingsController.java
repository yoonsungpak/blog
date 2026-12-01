package ng.yoonsu.blog.sitesettings.controller;

import jakarta.validation.Valid;
import ng.yoonsu.blog.common.response.ApiResponse;
import ng.yoonsu.blog.common.security.annotation.AdminOnly;
import ng.yoonsu.blog.sitesettings.dto.UpdateSiteSettingsRequest;
import ng.yoonsu.blog.sitesettings.service.SiteSettingsService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SiteSettingsController {
    private final SiteSettingsService service;

    public SiteSettingsController(SiteSettingsService service) {
        this.service = service;
    }

    @PutMapping("/api/admin/site-settings")
    @AdminOnly
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Void> update(@Valid @RequestBody UpdateSiteSettingsRequest request) {
        service.update(request);
        return ApiResponse.ok("SITE_SETTINGS_UPDATED");
    }
}
