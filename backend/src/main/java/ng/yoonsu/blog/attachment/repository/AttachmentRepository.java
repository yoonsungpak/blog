package ng.yoonsu.blog.attachment.repository;

import ng.yoonsu.blog.attachment.domain.Attachment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;

public interface AttachmentRepository extends JpaRepository<Attachment, String>, JpaSpecificationExecutor<Attachment> {
    List<Attachment> findAllByPost_Id(Long postId);
}
