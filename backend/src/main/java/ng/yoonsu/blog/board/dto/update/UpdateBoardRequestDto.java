package ng.yoonsu.blog.board.dto.update;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.util.Locale;

public record UpdateBoardRequestDto(
        String name,

        @Pattern(regexp = "[a-z0-9-]+", message = "게시판 URL에는 영문 소문자, 숫자, 하이픈(-)만 사용할 수 있습니다.")
        String url,

        Boolean isPublic,
        @Valid CategoryChange category
) {
    public UpdateBoardRequestDto {
        if (url != null) {
            url = url.strip().toLowerCase(Locale.ROOT);
        }
    }

    public record CategoryChange(@Positive Long id) {}
}
