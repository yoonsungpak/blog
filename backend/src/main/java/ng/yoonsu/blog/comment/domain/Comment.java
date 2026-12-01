package ng.yoonsu.blog.comment.domain;

import jakarta.persistence.*;
import ng.yoonsu.blog.post.domain.Post;
import ng.yoonsu.blog.user.domain.User;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@EntityListeners(AuditingEntityListener.class)
@Table(
        name = "comments"
)
public class Comment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "parent_id", referencedColumnName = "id",
            foreignKey = @ForeignKey(name = "fk_parent_id"))
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Comment parent;

    @OneToMany(mappedBy = "parent")
    @OrderBy("id ASC")
    private List<Comment> replies = new ArrayList<>();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "author_id", referencedColumnName = "id",
            foreignKey = @ForeignKey(name = "fk_author_id"))
    @OnDelete(action = OnDeleteAction.SET_NULL)
    private User author;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "post_id", referencedColumnName = "id",
            foreignKey = @ForeignKey(name = "fk_post_id"))
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Post post;

    @Column(nullable = false)
    private String content;

    @Column(nullable = true)
    private String nickname;

    @Column(nullable = true, name = "ip_prefix")
    private String ipPrefix;

    @Column(nullable = true)
    private String password;

    @Column(nullable = false, name = "is_post_author")
    private boolean isPostAuthor;

    @CreatedDate
    @Column(name = "created_at", updatable = false, nullable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = true)
    private Instant updatedAt;

    @Column(name = "deleted_at", nullable = true)
    private Instant deletedAt;

    protected Comment() {}

    public Comment(Comment parent, User author, Post post, String content, String nickname,
                   String ipPrefix, String hashedPassword, boolean isPostAuthor) {
        this.parent = parent;
        this.author = author;
        this.post = post;
        this.content = content;
        this.nickname = nickname;
        this.ipPrefix = ipPrefix;
        this.password = hashedPassword;
        this.isPostAuthor = isPostAuthor;

        if (author == null && (ipPrefix == null || password == null || nickname == null))
            throw new IllegalArgumentException("익명 댓글은 IP와 닉네임과 비밀번호가 필요합니다.");
        else if (author != null && (ipPrefix != null || password != null || nickname != null))
            throw new IllegalArgumentException("비익명 댓글은 IP와 닉네임과 비밀번호가 null이여야 합니다.");
    }

    public Long getId() {
        return this.id;
    }

    public Comment getParent() {
        return this.parent;
    }

    public List<Comment> getReplies() {
        return this.replies;
    }

    public User getAuthor() {
        return this.author;
    }

    public Post getPost() {
        return this.post;
    }

    public String getContent() {
        return this.content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getNickname() {
        if (author != null)
            return this.getAuthor().getNickname();
        else
            return this.nickname == null ? "탈퇴한 유저" : this.nickname;
    }

    public String getIpPrefix() {
        return this.ipPrefix;
    }

    public String getPassword() {
        return this.password;
    }

    public boolean isGuest() {
        return this.password != null;
    }

    public void changePassword(String hashed) {
        this.password = hashed;
    }

    public boolean isPostAuthor() {
        return this.isPostAuthor;
    }

    public Instant getCreatedAt() {
        return this.createdAt;
    }

    public Instant getUpdatedAt() {
        return this.updatedAt;
    }

    public boolean isDeleted() {
        return this.deletedAt != null;
    }

    public void delete() {
        if (deletedAt == null)
            this.deletedAt = Instant.now();
    }

    public void restore() {
        this.deletedAt = null;
    }
}
