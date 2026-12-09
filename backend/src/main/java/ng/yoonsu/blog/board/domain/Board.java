package ng.yoonsu.blog.board.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import ng.yoonsu.blog.post.domain.Post;
import ng.yoonsu.blog.user.domain.User;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

@Entity
@DynamicUpdate
@EntityListeners(AuditingEntityListener.class)
@Table(
        name = "boards",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_board_url",
                        columnNames = { "url" }
                )
        }
)
public class Board {
    @Getter
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Setter
    @Getter
    private String url;

    @Setter
    @Getter
    @Column
    private String name;

    @Setter
    @Getter
    @Column(nullable = false)
    private boolean isPublic = true;

    @Setter
    @Getter
    @Column(name = "display_order", nullable = false)
    @ColumnDefault("0")
    private long displayOrder;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id", foreignKey = @ForeignKey(name = "fk_boards_category"))
    @OnDelete(action = OnDeleteAction.SET_NULL)
    private Category category;

    @Getter
    @Column(name = "created_by", updatable = false)
    private String createdBy;

    // The stored creator ID remains available after the user is deleted.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by", insertable = false, updatable = false,
            foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
    private User creator;

    @Getter
    @OrderBy("id ASC")
    @OneToMany(mappedBy = "board", fetch = FetchType.LAZY)
    private List<Post> posts;

    @Getter
    @CreatedDate
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    @Getter
    @LastModifiedDate
    @Column(name = "updated_at")
    private Instant updatedAt;

    protected Board() {
    }

    public Board(String name, String url, String createdBy, Boolean isPublic) {
        this.name = name;
        this.url = url;
        this.createdBy = createdBy;
        this.isPublic = isPublic;
    }

    public Long getCategoryId() {
        return category == null ? null : category.getId();
    }

    public void moveToCategory(Category category) {
        Long nextId = category == null ? null : category.getId();
        if (!Objects.equals(getCategoryId(), nextId)) {
            this.category = category;
            this.displayOrder = 0;
        }
    }
}
