package ng.yoonsu.blog.attachment.domain;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import ng.yoonsu.blog.post.domain.Post;
import ng.yoonsu.blog.user.domain.User;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;

@Entity
@EntityListeners(AuditingEntityListener.class)
@Table(
        name = "attachments",
        indexes = {
                @Index(
                        name = "idx_attachment_post_id",
                        unique = false,
                        columnList = "post_id"
                )
        }
)
public class Attachment {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(name = "storage_key", nullable = false)
    private String storageKey;

    @Column(name = "original_filename", nullable = false, columnDefinition = "TEXT")
    private String originalFilename;

    @Column(name = "content_type", nullable = false)
    private String contentType;

    @Column(name = "size_bytes", nullable = false)
    private long sizeBytes;

    @Column(name = "is_image", nullable = false)
    private boolean isImage;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "uploaded_by", referencedColumnName = "id", nullable = true,
            foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
    @OnDelete(action = OnDeleteAction.NO_ACTION)
    private User uploadedBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "post_id", referencedColumnName = "id", nullable = true,
            foreignKey = @ForeignKey(name = "fk_attachment_post"))
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Post post;

    @CreatedDate
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Attachment() {}

    public Attachment(@NotNull String storageKey, @NotNull String originalFilename,
                      @NotNull String contentType, long sizeBytes, boolean isImage,
                      @NotNull User uploadedBy, Post post) {
        this.storageKey = storageKey;
        this.originalFilename = originalFilename;
        this.contentType = contentType;
        this.sizeBytes = sizeBytes;
        this.isImage = isImage;
        this.uploadedBy = uploadedBy;
        this.post = post;
    }

    public String getId() {
        return this.id;
    }

    public String getStorageKey() {
        return this.storageKey;
    }

    public String getOriginalFilename() {
        return this.originalFilename;
    }

    public String getContentType() {
        return this.contentType;
    }

    public long getSizeBytes() {
        return this.sizeBytes;
    }

    public User getUploadedBy() {
        return this.uploadedBy;
    }

    public boolean getIsImage() {
        return this.isImage;
    }

    public Post getPost() {
        return this.post;
    }

    public void setPost(Post post) {
        this.post = post;
    }

    public void attachTo(Post post) {
        this.post = post;
    }

    public Instant getCreatedAt() {
        return this.createdAt;
    }
}
