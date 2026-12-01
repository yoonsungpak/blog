package ng.yoonsu.blog.comment.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import ng.yoonsu.blog.auth.security.AuthenticatedUser;
import ng.yoonsu.blog.comment.dto.create.CreateCommentRequestDto;
import ng.yoonsu.blog.comment.dto.create.CreateCommentResponseDto;
import ng.yoonsu.blog.comment.dto.get.GetCommentResponseDto;
import ng.yoonsu.blog.comment.service.CommentService;
import ng.yoonsu.blog.common.response.ApiResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/boards/{boardSlug}/posts/{postId}/comments")
public class CommentController {
    private final CommentService commentService;

    public CommentController(CommentService commentService) {
        this.commentService = commentService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<CreateCommentResponseDto> create(
            @PathVariable String boardSlug,
            @PathVariable
            String postId,

            @RequestBody @Valid
            CreateCommentRequestDto requestDto,

            HttpServletRequest request,

            @AuthenticationPrincipal
            AuthenticatedUser authenticatedUser
    ) {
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
}
