package ng.yoonsu.blog.comment.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.List;

public record CommentSummery(
        long id,
        Long parentId,
        @JsonInclude(JsonInclude.Include.NON_NULL) List<CommentSummery> replies,
        @NotNull String nickname,
        @NotNull String content,
        String authorId,
        boolean isGuest,
        @JsonInclude(JsonInclude.Include.NON_NULL) String ipPrefix,
        boolean isPostAuthor,
        Instant createdAt
) {}
