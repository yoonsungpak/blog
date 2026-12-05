package ng.yoonsu.blog.attachment.exception;

import ng.yoonsu.blog.common.exception.ErrorCode;
import org.springframework.http.HttpStatus;

public enum AttachmentErrorCode implements ErrorCode {
    FILE_EMPTY(HttpStatus.BAD_REQUEST, "FILE_EMPTY", "파일이 빈 파일입니다."),
    FILE_EXTENSION_MISSING(HttpStatus.BAD_REQUEST, "FILE_EXTENSION_MISSING", "파일 확장자가 누락되었습니다."),
    FILE_EXTENSION_NOT_ALLOWED(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "FILE_EXTENSION_NOT_ALLOWED", "허용되지 않은 파일 확장자입니다."),
    FILE_MIME_TYPE_NOT_ALLOWED(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "FILE_MIME_TYPE_NOT_ALLOWED", "허용되지 않는 MIME 타입입니다."),
    FILE_TYPE_MISMATCH(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "FILE_TYPE_MISMATCH", "파일 확장자와 실제 MIME 타입이 불일치합니다."),
    FILE_SIZE_EXCEEDED(HttpStatus.CONTENT_TOO_LARGE, "FILE_SIZE_EXCEEDED", "파일 용량이 허용하는 용량을 초과하였습니다."),
    IMAGE_SIZE_EXCEEDED(HttpStatus.CONTENT_TOO_LARGE, "IMAGE_SIZE_EXCEEDED", "이미지는 파일당 10 MB까지 업로드할 수 있습니다."),
    IMAGE_DIMENSIONS_EXCEEDED(HttpStatus.CONTENT_TOO_LARGE, "IMAGE_DIMENSIONS_EXCEEDED", "이미지는 4천만 픽셀까지 처리할 수 있습니다."),
    IMAGE_PROCESSING_FAILED(HttpStatus.BAD_REQUEST, "IMAGE_PROCESSING_FAILED", "이미지 파일을 읽을 수 없습니다."),
    ATTACHMENT_COUNT_EXCEEDED(HttpStatus.BAD_REQUEST, "ATTACHMENT_COUNT_EXCEEDED", "일반 첨부파일은 글당 5개까지 추가할 수 있습니다."),
    ATTACHMENT_TOTAL_SIZE_EXCEEDED(HttpStatus.CONTENT_TOO_LARGE, "ATTACHMENT_TOTAL_SIZE_EXCEEDED", "일반 첨부파일 합계는 글당 50 MB까지 추가할 수 있습니다."),
    FILE_VALIDATION_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "FILE_VALIDATION_FAILED", "파일 검증 처리를 실패했습니다."),
    FILE_STORAGE_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "FILE_STORAGE_FAILED", "파일을 저장하지 못했습니다."),
    FILE_DELETE_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "FILE_DELETE_FAILED", "저장된 파일을 삭제하지 못했습니다."),
    FILE_STORAGE_READ_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "FILE_STORAGE_READ_FAILED", "첨부파일 저장소를 읽지 못했습니다."),
    ATTACHMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "ATTACHMENT_NOT_FOUND", "첨부파일을 찾을 수 없습니다."),
    ATTACHMENT_ALREADY_LINKED(HttpStatus.CONFLICT, "ATTACHMENT_ALREADY_LINKED", "다른 게시글에 연결된 첨부파일입니다.");

    private final HttpStatus status;
    private final String code;
    private final String message;

    AttachmentErrorCode(HttpStatus status, String code, String message) {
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
