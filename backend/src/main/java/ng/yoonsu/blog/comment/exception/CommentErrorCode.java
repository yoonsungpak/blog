package ng.yoonsu.blog.comment.exception;

import ng.yoonsu.blog.common.exception.ErrorCode;
import org.springframework.http.HttpStatus;

public enum CommentErrorCode implements ErrorCode {
    COMMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "COMMENT_NOT_FOUND", "댓글을 찾을 수 없습니다."),
    COMMENT_DEPTH_EXCEEDED(HttpStatus.BAD_REQUEST, "COMMENT_DEPTH_EXCEED", "대댓글에는 댓글을 작성할 수 없습니다."),
    PARENT_COMMENT_POST_MISMATCH(HttpStatus.BAD_REQUEST, "PARENT_COMMENT_POST_MISMATCH", "요청하신 게시글과 댓글의 게시글이 일치하지 않습니다.");

    private final HttpStatus status;
    private final String code;
    private final String message;

    CommentErrorCode(HttpStatus status, String code ,String message) {
        this.status = status;
        this.code = code;
        this.message = message;
    }

    public HttpStatus getStatus() {
        return this.status;
    }

    public String getCode() {
        return this.code;
    }

    public String getMessage() {
        return this.message;
    }
}
