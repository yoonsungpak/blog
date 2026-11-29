package ng.yoonsu.blog.common.security.exception;

import ng.yoonsu.blog.common.exception.BusinessException;
import ng.yoonsu.blog.common.exception.CommonErrorCode;

public class NotWriterException extends BusinessException {
    public NotWriterException() {
        super(CommonErrorCode.ACCESS_DENIED);
    }
}
