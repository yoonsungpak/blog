package ng.yoonsu.blog.post.dto.update;

import com.fasterxml.jackson.annotation.JsonProperty;

public record UpdatePostRequestDto(
        @JsonProperty(value = "board_id")
        String boardId,

        String title,
        String content,

        @JsonProperty("image_ids")
        String[] imageIds,

        @JsonProperty("file_ids")
        String[] fileIds,

        @JsonProperty("cover_image_id")
        String coverImageId
) {}
