package ng.yoonsu.blog.about.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import ng.yoonsu.blog.about.dto.get.GetAboutResponseDto;
import ng.yoonsu.blog.about.dto.set.SetAboutRequestDto;
import ng.yoonsu.blog.about.service.AboutService;
import ng.yoonsu.blog.common.response.ApiResponse;
import ng.yoonsu.blog.common.security.annotation.AdminOnly;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/about")
public class AboutController {

    private final AboutService aboutService;

    @GetMapping
    public ApiResponse<GetAboutResponseDto> getAbout() {
        return ApiResponse.ok("SUCCESS", aboutService.getAbout());
    }

    @PatchMapping
    @AdminOnly
    @PreAuthorize("isAuthenticated()")
    @ResponseStatus(HttpStatus.OK)
    public ApiResponse<Void> setAbout(@RequestBody @Valid SetAboutRequestDto requestDto) {
        aboutService.update(requestDto);
        return ApiResponse.ok("SUCCESS");
    }
}
