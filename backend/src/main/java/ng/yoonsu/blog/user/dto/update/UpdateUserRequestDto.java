package ng.yoonsu.blog.user.dto.update;

import jakarta.validation.constraints.Pattern;
import ng.yoonsu.blog.user.domain.Role;

public record UpdateUserRequestDto(
        @Pattern(
                regexp = "^[ -~]{10,50}$",
                message = "비밀번호는 10~50자로 입력해 주세요. 영문 대소문자, 숫자, 특수문자(!, @, # 등), 공백을 사용할 수 있습니다."
        )
        String password,
        String oldPassword,
        String nickname,
        Role role
) {}
