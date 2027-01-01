package ng.yoonsu.blog.sitesettings.service;

import java.util.Locale;
import ng.yoonsu.blog.sitesettings.domain.SiteSettings;
import ng.yoonsu.blog.sitesettings.dto.UpdateSiteSettingsRequest;
import ng.yoonsu.blog.sitesettings.repository.SiteSettingsRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SiteSettingsService {
    private final SiteSettingsRepository repository;

    public SiteSettingsService(SiteSettingsRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public void initialize() {
        if (!repository.existsById(SiteSettings.SINGLETON_ID)) {
            repository.save(SiteSettings.defaults());
        }
    }

    @Transactional
    public void update(UpdateSiteSettingsRequest request) {
        var settings = repository.findById(SiteSettings.SINGLETON_ID).orElseThrow();
        var themeColor = request.themeColor() == null ? null : request.themeColor().toLowerCase(Locale.ROOT);
        settings.update(request.siteTitle().strip(), strip(request.siteDescription()),
                strip(request.profileName()), strip(request.profileBio()), themeColor, request.githubUrl());
        settings.updateAboutEnabled(request.aboutEnabled());
        settings.updateImages(request.faviconImage(), request.profileImage());
    }

    public record AboutSettings(boolean enabled, String content) {}

    @Transactional(readOnly = true)
    public AboutSettings getAbout() {
        var settings = repository.findById(SiteSettings.SINGLETON_ID).orElseThrow();
        return new AboutSettings(settings.isAboutEnabled(), settings.getAboutContent());
    }

    @Transactional
    public void updateAbout(String aboutContent) {
        var settings = repository.findById(SiteSettings.SINGLETON_ID).orElseThrow();
        settings.updateAbout(aboutContent);
    }

    private static String strip(String value) {
        return value == null ? "" : value.strip();
    }
}
