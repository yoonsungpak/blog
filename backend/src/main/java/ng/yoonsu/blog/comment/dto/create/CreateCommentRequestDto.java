package ng.yoonsu.blog.comment.dto.create;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateCommentRequestDto(
        @NotBlank(message = "댓글 내용을 입력해 주세요.")
        @Size(max = 255, message = "댓글은 최대 255자까지 작성할 수 있습니다.")
        String content,

        @JsonProperty("parent_id")
        @JsonAlias("parentId")
        String parentId,
        @Size(max = 255)
        String nickname,
        @Size(max = 255)
        String password
) {}
