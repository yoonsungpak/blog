package ng.yoonsu.blog.comment.repository;

import ng.yoonsu.blog.comment.domain.Comment;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.Optional;

public interface CommentRepository extends JpaRepository<Comment, Long>, JpaSpecificationExecutor<Comment> {
    Optional<Comment> findByIdAndDeletedAtIsNull(long id);

    @EntityGraph(attributePaths = {"author", "replies", "replies.author"})
    Optional<Comment> findByIdAndPostIdAndDeletedAtIsNull(long commentId, long postId);

    @EntityGraph(attributePaths = {"author", "replies", "replies.author"})
    List<Comment> findByPostIdAndParentIsNullAndDeletedAtIsNullOrderByIdAsc(long postId);
}
