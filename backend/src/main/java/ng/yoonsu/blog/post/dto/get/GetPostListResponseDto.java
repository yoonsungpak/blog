package ng.yoonsu.blog.post.dto.get;

import ng.yoonsu.blog.post.dto.summery.PostSummary;

import java.util.List;

public record GetPostListResponseDto(List<PostSummary> posts, boolean hasNext) {}
