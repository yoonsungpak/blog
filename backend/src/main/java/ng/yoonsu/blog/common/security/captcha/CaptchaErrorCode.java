package ng.yoonsu.blog.common.security.captcha;

import ng.yoonsu.blog.common.exception.ErrorCode;
import org.springframework.http.HttpStatus;

enum CaptchaErrorCode implements ErrorCode {
    INVALID(HttpStatus.BAD_REQUEST, "CAPTCHA_INVALID", "자동화 방지 확인을 다시 진행해 주세요."),
    UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "CAPTCHA_UNAVAILABLE", "자동화 방지 확인을 처리하지 못했습니다. 잠시 후 다시 시도해 주세요.");

    private final HttpStatus status;
    private final String code;
    private final String message;

    CaptchaErrorCode(HttpStatus status, String code, String message) {
        this.status = status;
        this.code = code;
        this.message = message;
    }

    @Override public HttpStatus getStatus() { return status; }
    @Override public String getCode() { return code; }
    @Override public String getMessage() { return message; }
}
