package ng.yoonsu.blog.board.domain;

import jakarta.persistence.*;
import ng.yoonsu.blog.user.domain.User;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;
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
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String url;

    @Column
    private String name;

    @Column(nullable = false)
    private boolean isPublic = true;

    @Column(name = "display_order", nullable = false)
    @ColumnDefault("0")
    private long displayOrder;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id", foreignKey = @ForeignKey(name = "fk_boards_category"))
    @OnDelete(action = OnDeleteAction.SET_NULL)
    private Category category;

    @Column(name = "created_by", updatable = false)
    private String createdBy;

    // The stored creator ID remains available after the user is deleted.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by", insertable = false, updatable = false,
            foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
    private User creator;

    @CreatedDate
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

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

    public Long getId() {
        return this.id;
    }

    public String getUrl() {
        return this.url;
    }

    public void setUrl(String url) {
        this.url = url;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public boolean getPublic() {
        return this.isPublic;
    }

    public void setPublic(boolean isPublic) {
        this.isPublic = isPublic;
    }

    public long getDisplayOrder() {
        return this.displayOrder;
    }

    public void setDisplayOrder(long displayOrder) {
        this.displayOrder = displayOrder;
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

    public String getCreatedBy() {
        return this.createdBy;
    }

    public Instant getCreatedAt() {
        return this.createdAt;
    }

    public Instant getUpdatedAt() {
        return this.updatedAt;
    }
}
