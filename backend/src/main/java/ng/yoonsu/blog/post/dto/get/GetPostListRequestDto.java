package ng.yoonsu.blog.post.dto.get;

import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.BindParam;

public record GetPostListRequestDto(
        @NotBlank(message = "게시글 아이디는 필수입니다.")
        @BindParam("last_id")
        String rawLastPostId
) {}
