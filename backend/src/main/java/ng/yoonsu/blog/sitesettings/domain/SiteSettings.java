package ng.yoonsu.blog.sitesettings.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.ColumnDefault;

@Entity
@Table(name = "site_settings")
public class SiteSettings {
    public static final int SINGLETON_ID = 1;
    public static final String DEFAULT_THEME_COLOR = "#28533c";

    @Id
    private Integer id;

    @Column(name = "site_title", nullable = false, length = 80)
    private String siteTitle;

    @Column(name = "site_description", nullable = false, length = 200)
    private String siteDescription;

    @Column(name = "profile_name", nullable = false, length = 80)
    private String profileName;

    @Column(name = "profile_bio", nullable = false, length = 1000)
    private String profileBio;

    @ColumnDefault("'" + DEFAULT_THEME_COLOR + "'")
    @Column(name = "theme_color", nullable = false, length = 7)
    private String themeColor;

    @ColumnDefault("''")
    @Column(name = "github_url", nullable = false, length = 500)
    private String githubUrl;

    @Column(name = "favicon_image", columnDefinition = "TEXT")
    private String faviconImage;

    @Column(name = "profile_image", columnDefinition = "TEXT")
    private String profileImage;

    @ColumnDefault("0")
    @Column(name = "about_enabled", nullable = false)
    private boolean aboutEnabled;

    @Column(name = "about_content", columnDefinition = "TEXT")
    private String aboutContent;

    protected SiteSettings() {}

    public static SiteSettings defaults() {
        var settings = new SiteSettings();
        settings.id = SINGLETON_ID;
        settings.update("Blog", "블로그를 만들면서 결정한 것과 배운 것을 기록합니다.",
                "", "", DEFAULT_THEME_COLOR, "");
        return settings;
    }

    public void update(String siteTitle, String siteDescription, String profileName, String profileBio,
                       String themeColor, String githubUrl) {
        this.siteTitle = siteTitle;
        this.siteDescription = siteDescription;
        this.profileName = profileName;
        this.profileBio = profileBio;
        if (themeColor != null) {
            this.themeColor = themeColor;
        }
        if (githubUrl != null) {
            this.githubUrl = githubUrl;
        }
    }

    public void updateImages(String faviconImage, String profileImage) {
        if (faviconImage != null) {
            this.faviconImage = faviconImage.isEmpty() ? null : faviconImage;
        }
        if (profileImage != null) {
            this.profileImage = profileImage.isEmpty() ? null : profileImage;
        }
    }

    public boolean isAboutEnabled() {
        return aboutEnabled;
    }

    public String getAboutContent() {
        return aboutContent;
    }

    public void updateAbout(String aboutContent) {
        this.aboutContent = aboutContent;
    }

    public void updateAboutEnabled(Boolean aboutEnabled) {
        if (aboutEnabled != null) {
            this.aboutEnabled = aboutEnabled;
        }
    }

}
