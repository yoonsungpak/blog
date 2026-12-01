package ng.yoonsu.blog.comment.dto.create;

import ng.yoonsu.blog.comment.dto.CommentSummery;

public record CreateCommentResponseDto(
        CommentSummery comments
) {}
