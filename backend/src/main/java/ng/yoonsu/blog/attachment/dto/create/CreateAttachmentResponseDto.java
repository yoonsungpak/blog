package ng.yoonsu.blog.attachment.dto.create;

public record CreateAttachmentResponseDto(String url, AttachmentSummary attachment) {
    public record AttachmentSummary(
            String id,
            String originalFilename,
            long sizeBytes,
            String uploadedBy
    ) {}
}
