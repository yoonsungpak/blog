package ng.yoonsu.blog.sitesettings.config;

import ng.yoonsu.blog.sitesettings.service.SiteSettingsService;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class SiteSettingsInitializer implements ApplicationRunner {
    private final SiteSettingsService service;

    public SiteSettingsInitializer(SiteSettingsService service) {
        this.service = service;
    }

    @Override
    public void run(ApplicationArguments args) {
        service.initialize();
    }
}
