package ng.yoonsu.blog.cleanup.service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;
import ng.yoonsu.blog.attachment.repository.AttachmentRepository;
import ng.yoonsu.blog.attachment.service.AttachmentService;
import ng.yoonsu.blog.common.exception.BusinessException;
import ng.yoonsu.blog.post.exception.PostErrorCode;
import ng.yoonsu.blog.post.repository.PostRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CleanupService {
    private static final Duration UPLOAD_GRACE_PERIOD = Duration.ofHours(24);

    private final PostRepository posts;
    private final AttachmentRepository attachments;
    private final AttachmentService attachmentService;

    public CleanupService(PostRepository posts, AttachmentRepository attachments, AttachmentService attachmentService) {
        this.posts = posts;
        this.attachments = attachments;
        this.attachmentService = attachmentService;
    }

    @Transactional(readOnly = true)
    public CleanupTargets list() {
        var deletedPosts = posts.findByDeletedAtIsNotNullOrderByDeletedAtDescIdDesc().stream()
                .map(post -> new DeletedPost(post.getId(), post.getTitle(), post.getBoard().getName(), post.getDeletedAt()))
                .toList();
        var cutoff = orphanCutoff();
        var detached = attachments.findOrphans(cutoff).stream()
                .map(file -> new OrphanFile(file.getId(), file.getOriginalFilename(),
                        file.getSizeBytes(), file.getCreatedAt(), false));
        var unregistered = attachmentService.findUnregisteredFiles(cutoff).stream()
                .map(file -> new OrphanFile(file.name(), file.name(), file.sizeBytes(), file.modifiedAt(), true));
        var orphanFiles = Stream.concat(detached, unregistered).toList();
        return new CleanupTargets(deletedPosts, orphanFiles, UPLOAD_GRACE_PERIOD.toHours());
    }

    @Transactional
    public void purgePost(Long id) {
        var post = posts.findByIdAndDeletedAtIsNotNull(id)
                .orElseThrow(() -> new BusinessException(PostErrorCode.POST_NOT_FOUND));
        for (var attachment : attachments.findAllByPost_Id(id)) {
            attachment.setPost(null);
        }
        attachments.flush();
        posts.delete(post);
    }

    public void purgeFile(String id) {
        attachmentService.purgeOrphan(id, orphanCutoff());
    }

    public void purgeStorageFile(String key) {
        attachmentService.purgeUnregisteredFile(key, orphanCutoff());
    }

    private static Instant orphanCutoff() {
        return Instant.now().minus(UPLOAD_GRACE_PERIOD);
    }

    public record CleanupTargets(List<DeletedPost> deletedPosts, List<OrphanFile> orphanFiles, long uploadGraceHours) {}
    public record DeletedPost(long id, String title, String boardName, Instant deletedAt) {}
    public record OrphanFile(String id, String name, long sizeBytes, Instant createdAt, boolean storageOnly) {}
}
