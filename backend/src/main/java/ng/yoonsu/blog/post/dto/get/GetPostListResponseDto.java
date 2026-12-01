package ng.yoonsu.blog.post.dto.get;

import java.time.Instant;
import java.util.List;

public record GetPostListResponseDto(List<PostSummary> posts, boolean hasNext) {
    public record PostSummary(
            Long id,
            String title,
            String content,
            Instant createdAt,
            String boardUrl,
            String boardName,
            String coverImageId
    ) {}
}
