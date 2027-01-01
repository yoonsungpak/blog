package ng.yoonsu.blog.post.dto.get;

import ng.yoonsu.blog.post.dto.summery.PostSummary;

public record GetPostResponseDto(
        PostSummary post
) {}
