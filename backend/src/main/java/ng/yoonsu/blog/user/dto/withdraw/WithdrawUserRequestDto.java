package ng.yoonsu.blog.user.dto.withdraw;

import jakarta.validation.constraints.NotBlank;

public record WithdrawUserRequestDto(
        @NotBlank(message = "현재 비밀번호를 입력해 주세요.")
        String password
) {}
