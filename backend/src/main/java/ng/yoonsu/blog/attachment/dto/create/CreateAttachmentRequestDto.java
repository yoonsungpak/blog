package ng.yoonsu.blog.attachment.dto.create;

import jakarta.validation.constraints.NotNull;
import org.springframework.web.multipart.MultipartFile;

public record CreateAttachmentRequestDto(
        @NotNull(message = "파일은 필수입니다.")
        MultipartFile file,

        @NotNull(message = "이미지 여부는 필수입니다.")
        Boolean isImage
) {}
