package ng.yoonsu.blog.about.service;

import lombok.RequiredArgsConstructor;
import ng.yoonsu.blog.about.dto.get.GetAboutResponseDto;
import ng.yoonsu.blog.about.dto.set.SetAboutRequestDto;
import ng.yoonsu.blog.common.exception.BusinessException;
import ng.yoonsu.blog.common.exception.CommonErrorCode;
import ng.yoonsu.blog.common.security.HtmlContentSanitizer;
import ng.yoonsu.blog.sitesettings.service.SiteSettingsService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AboutService {

    private final SiteSettingsService siteSettingsService;

    public GetAboutResponseDto getAbout() {
        var about = siteSettingsService.getAbout();
        if (!about.enabled()) {
            throw new BusinessException(CommonErrorCode.NOT_FOUND);
        }
        return new GetAboutResponseDto(about.content());
    }

    @Transactional
    public void update(SetAboutRequestDto requestDto) {
        var about = siteSettingsService.getAbout();
        if (!about.enabled()) {
            throw new BusinessException(CommonErrorCode.NOT_FOUND);
        }

        var content = requestDto.content();
        var sanitized = content == null || content.isBlank() ? "" : HtmlContentSanitizer.sanitize(content);
        siteSettingsService.updateAbout(sanitized.isBlank() ? null : sanitized);
    }
}
