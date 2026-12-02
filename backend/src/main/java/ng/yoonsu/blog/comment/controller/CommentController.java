package ng.yoonsu.blog.comment.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import ng.yoonsu.blog.auth.security.AuthenticatedUser;
import ng.yoonsu.blog.comment.dto.create.CreateCommentRequestDto;
import ng.yoonsu.blog.comment.dto.create.CreateCommentResponseDto;
import ng.yoonsu.blog.comment.dto.delete.DeleteCommentRequestDto;
import ng.yoonsu.blog.comment.dto.get.GetCommentResponseDto;
import ng.yoonsu.blog.comment.dto.update.UpdateCommentRequestDto;
import ng.yoonsu.blog.comment.service.CommentService;
import ng.yoonsu.blog.common.response.ApiResponse;
import ng.yoonsu.blog.common.security.captcha.CaptchaVerifier;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/boards/{boardSlug}/posts/{postId}/comments")
public class CommentController {
    private final CommentService commentService;
    private final CaptchaVerifier captchaVerifier;

    public CommentController(CommentService commentService, CaptchaVerifier captchaVerifier) {
        this.commentService = commentService;
        this.captchaVerifier = captchaVerifier;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<CreateCommentResponseDto> create(
            @PathVariable String boardSlug,
            @PathVariable
            String postId,

            @RequestBody @Valid
            CreateCommentRequestDto requestDto,

            @RequestHeader(name = CaptchaVerifier.TOKEN_HEADER, required = false) String captchaToken,

            HttpServletRequest request,

            @AuthenticationPrincipal
            AuthenticatedUser authenticatedUser
    ) {
        if (authenticatedUser == null) {
            captchaVerifier.verifyTurnstile(captchaToken, "guest_comment");
        }
        var response = commentService.create(boardSlug, postId, requestDto, request.getRemoteAddr(), authenticatedUser);
        return ApiResponse.ok("COMMENT_CREATED", response);
    }

    @GetMapping
    public ApiResponse<GetCommentResponseDto> list(@PathVariable String boardSlug, @PathVariable String postId,
                                                 @AuthenticationPrincipal AuthenticatedUser authenticatedUser) {
        return ApiResponse.ok("COMMENTS_FOUND", commentService.getFromPostId(boardSlug, postId, authenticatedUser));
    }

    @GetMapping("/{commentId}")
    public ApiResponse<GetCommentResponseDto> get(@PathVariable String boardSlug, @PathVariable String postId,
                                                @PathVariable String commentId,
                                                @AuthenticationPrincipal AuthenticatedUser authenticatedUser) {
        return ApiResponse.ok("COMMENT_FOUND", commentService.getFromId(boardSlug, postId, commentId, authenticatedUser));
    }

    @PatchMapping("/{commentId}")
    public ApiResponse<Void> update(@PathVariable String boardSlug, @PathVariable String postId,
                                     @PathVariable String commentId,
                                     @RequestBody @Valid UpdateCommentRequestDto request,
                                     @AuthenticationPrincipal AuthenticatedUser authenticatedUser) {
        commentService.update(boardSlug, postId, commentId, request, authenticatedUser);
        return ApiResponse.ok("COMMENT_UPDATED");
    }

    @DeleteMapping("/{commentId}")
    public ApiResponse<Void> delete(
            @PathVariable
            String boardSlug,

            @PathVariable
            String postId,

            @PathVariable
            String commentId,

            @RequestBody(required = false)
            @Valid
            DeleteCommentRequestDto request,

            @AuthenticationPrincipal
            AuthenticatedUser authenticatedUser
    ) {
        commentService.delete(boardSlug, postId, commentId, request, authenticatedUser);
        return ApiResponse.ok("COMMENT_DELETED");
    }
}
