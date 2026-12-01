package ng.yoonsu.blog.sitesettings.repository;

import ng.yoonsu.blog.sitesettings.domain.SiteSettings;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SiteSettingsRepository extends JpaRepository<SiteSettings, Integer> {}
