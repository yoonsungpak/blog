package ng.yoonsu.blog.post.dto.create;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;

public record CreatePostRequestDto(
        @NotBlank(message = "제목을 입력해주세요.")
        String title,

        @NotBlank(message = "내용을 입력해주세요.")
        String content,

        @NotBlank(message = "게시판을 입력해주세요.")
        @JsonProperty(value = "board_id")
        String rawBoardId,

        @JsonProperty(value = "image_ids")
        String[] imageIds,

        @JsonProperty(value = "file_ids")
        String[] fileIds,

        @JsonProperty(value = "cover_image_id")
        String coverImageId
) {}
