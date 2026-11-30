package ng.yoonsu.blog.post.repository;

import ng.yoonsu.blog.post.domain.Post;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface PostRepository extends JpaRepository<Post, Long>, JpaSpecificationExecutor<Post> {
    @EntityGraph(attributePaths = "board")
    Slice<Post> findByDeletedAtIsNullAndBoard_UrlNotAndBoard_IsPublicTrueOrderByIdAsc(
            String excludedBoardUrl, Pageable pageable);

    @EntityGraph(attributePaths = "board")
    Slice<Post> findByIdGreaterThanAndDeletedAtIsNullAndBoard_UrlNotAndBoard_IsPublicTrueOrderByIdAsc(
            Long lastPostId, String excludedBoardUrl, Pageable pageable);
}
