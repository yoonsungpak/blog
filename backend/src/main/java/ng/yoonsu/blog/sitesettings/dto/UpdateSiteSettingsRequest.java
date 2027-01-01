package ng.yoonsu.blog.sitesettings.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateSiteSettingsRequest(
        @NotBlank(message = "사이트 제목을 입력해 주세요.")
        @Size(max = 80, message = "사이트 제목은 80자까지 입력할 수 있습니다.")
        String siteTitle,

        @Size(max = 200, message = "사이트 소개는 200자까지 입력할 수 있습니다.")
        String siteDescription,

        @Size(max = 80, message = "프로필 이름은 80자까지 입력할 수 있습니다.")
        String profileName,

        @Size(max = 1000, message = "프로필 소개는 1000자까지 입력할 수 있습니다.")
        String profileBio,

        @Pattern(regexp = "#[0-9a-fA-F]{6}", message = "테마 색상은 #RRGGBB 형식으로 입력해 주세요.")
        String themeColor,

        @Size(max = 500, message = "GitHub 주소는 500자까지 입력할 수 있습니다.")
        @Pattern(regexp = "(?i)(?:https://github\\.com/[^\\s\\\\]+)?",
                message = "https://github.com/으로 시작하는 GitHub 주소를 입력해 주세요.")
        String githubUrl,

        @Size(max = 350000, message = "파비콘은 256 KiB까지 업로드할 수 있습니다.")
        @Pattern(regexp = "(?:data:image/(?:png|x-icon|vnd\\.microsoft\\.icon);base64,[A-Za-z0-9+/]+={0,2})?",
                message = "파비콘은 PNG 또는 ICO 형식이어야 합니다.")
        String faviconImage,

        @Size(max = 1398130, message = "프로필 사진은 1 MiB까지 업로드할 수 있습니다.")
        @Pattern(regexp = "(?:data:image/(?:png|jpeg|webp);base64,[A-Za-z0-9+/]+={0,2})?",
                message = "프로필 사진은 PNG, JPEG 또는 WebP 형식이어야 합니다.")
        String profileImage,

        Boolean aboutEnabled
) {}
