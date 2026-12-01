package ng.yoonsu.blog.post.repository;

import jakarta.validation.constraints.NotNull;
import ng.yoonsu.blog.post.domain.Post;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;
import java.util.List;

public interface PostRepository extends JpaRepository<Post, Long>, JpaSpecificationExecutor<Post> {
    @EntityGraph(attributePaths = "board")
    Slice<Post> findByDeletedAtIsNullAndBoard_UrlNotAndBoard_IsPublicTrueOrderByIdAsc(
            String excludedBoardUrl, Pageable pageable);

    @EntityGraph(attributePaths = "board")
    Slice<Post> findByIdGreaterThanAndDeletedAtIsNullAndBoard_UrlNotAndBoard_IsPublicTrueOrderByIdAsc(
            Long lastPostId, String excludedBoardUrl, Pageable pageable);

    Optional<Post> findByIdAndDeletedAtIsNull(@NotNull Long id);

    Optional<Post> findByIdAndBoard_UrlAndDeletedAtIsNull(Long id, String boardUrl);

    @EntityGraph(attributePaths = "board")
    List<Post> findByDeletedAtIsNotNullOrderByDeletedAtDescIdDesc();

    Optional<Post> findByIdAndDeletedAtIsNotNull(Long id);
}
