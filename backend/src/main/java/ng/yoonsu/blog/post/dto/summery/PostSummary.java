package ng.yoonsu.blog.post.dto.summery;

import ng.yoonsu.blog.post.domain.Post;

import java.time.Instant;

public record PostSummary(
        Long id,
        String title,
        String content,
        Instant createdAt,
        String boardUrl,
        String boardName,
        String coverImageId
) {
    public static PostSummary from(Post post) {
        var board = post.getBoard();
        return new PostSummary(
                post.getId(),
                post.getTitle(),
                post.getContent(),
                post.getCreatedAt(),
                board.getUrl(),
                board.getName(),
                post.getCoverImage() != null ? post.getCoverImage().getId() : null
        );
    }
}