package ng.yoonsu.blog.post.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import ng.yoonsu.blog.auth.security.AuthenticatedUser;
import ng.yoonsu.blog.common.response.ApiResponse;
import ng.yoonsu.blog.common.security.annotation.WriterOnly;
import ng.yoonsu.blog.common.security.captcha.CaptchaVerifier;
import ng.yoonsu.blog.post.dto.create.CreatePostRequestDto;
import ng.yoonsu.blog.post.dto.get.GetPostListRequestDto;
import ng.yoonsu.blog.post.dto.get.GetPostListResponseDto;
import ng.yoonsu.blog.post.dto.get.GetPostResponseDto;
import ng.yoonsu.blog.post.dto.update.UpdatePostRequestDto;
import ng.yoonsu.blog.post.service.PostService;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/posts")
public class PostController {

    private final PostService postService;
    private final CaptchaVerifier captchaVerifier;

    @PostMapping({"/", ""})
    @ResponseStatus(HttpStatus.CREATED)
    @WriterOnly
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Void> create(
            @Valid @RequestBody
            CreatePostRequestDto request,

            @RequestHeader(name = CaptchaVerifier.TOKEN_HEADER, required = false) String captchaToken,

            @AuthenticationPrincipal
            AuthenticatedUser authenticatedUser
    ) {
        captchaVerifier.verifyTurnstile(captchaToken, "post_create");
        postService.create(request, authenticatedUser);
        return ApiResponse.ok("POST_CREATED");
    }

    @GetMapping({ "/", "" })
    @ResponseStatus(HttpStatus.OK)
    public ApiResponse<GetPostListResponseDto> getPostList(
            @Valid @ModelAttribute GetPostListRequestDto request) {
        return ApiResponse.ok("SUCCESS", postService.getPostList(request));
    }

    @GetMapping("/{postId}")
    @ResponseStatus(HttpStatus.OK)
    public ApiResponse<GetPostResponseDto> getPost(@PathVariable long postId,
                                                   @AuthenticationPrincipal AuthenticatedUser authenticatedUser) {
        var response = postService.getPost(postId, authenticatedUser);
        return ApiResponse.ok("SUCCESS", response);
    }

    @PatchMapping("/{postId}")
    @ResponseStatus(HttpStatus.OK)
    @WriterOnly
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Void> update(
            @Valid @RequestBody
            UpdatePostRequestDto request,

            @PathVariable(name = "postId")
            String postId,

            @AuthenticationPrincipal
            AuthenticatedUser authenticatedUser
    ) {
        postService.update(postId, request, authenticatedUser);
        return ApiResponse.ok("POST_UPDATED");
    }

    @DeleteMapping("/{postId}")
    @ResponseStatus(HttpStatus.OK)
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Void> delete(
            @PathVariable(name = "postId") String rawPostId,
            @AuthenticationPrincipal AuthenticatedUser user
    ) {
        postService.delete(rawPostId, user);
        return ApiResponse.ok("POST_DELETED");
    }
}
