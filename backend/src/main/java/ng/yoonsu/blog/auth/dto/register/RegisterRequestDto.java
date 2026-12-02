package ng.yoonsu.blog.auth.dto.register;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequestDto(
        @NotBlank(message = "아이디를 입력해 주세요.")
        @Pattern(
                regexp = "^[a-z0-9_]{4,12}$",
                message = "아이디는 영문, 숫자, 언더바(_)으로 구성된 4~12자리여야 합니다."
        )
        String username,

        @NotBlank(message = "비밀번호를 입력해 주세요.")
        @Pattern(
                regexp = "^[ -~]{10,50}$",
                message = "비밀번호는 10~50자로 입력해 주세요. 영문 대소문자, 숫자, 특수문자(!, @, # 등), 공백을 사용할 수 있습니다."
        )
        String password,

        @Size(max = 255, message = "닉네임은 255자 이하여야 합니다.")
        String nickname
) {}
