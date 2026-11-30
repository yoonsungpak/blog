package ng.yoonsu.blog.post.dto.update;

import com.fasterxml.jackson.annotation.JsonProperty;

public record UpdatePostRequestDto(
        @JsonProperty(value = "board_id")
        String boardId,

        String title,
        String content
) {}