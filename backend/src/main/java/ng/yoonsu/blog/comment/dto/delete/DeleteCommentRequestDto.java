package ng.yoonsu.blog.comment.dto.delete;

import jakarta.validation.constraints.Size;

public record DeleteCommentRequestDto(
        @Size(max = 255)
        String password
) {}
