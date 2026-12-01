package ng.yoonsu.blog.comment.dto.get;

import ng.yoonsu.blog.comment.dto.CommentSummery;
import java.util.List;

public record GetCommentResponseDto(
        List<CommentSummery> comments
) {}
