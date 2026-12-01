package ng.yoonsu.blog.attachment.repository;

import ng.yoonsu.blog.attachment.domain.Attachment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;

public interface AttachmentRepository extends JpaRepository<Attachment, String>, JpaSpecificationExecutor<Attachment> {
    List<Attachment> findAllByPost_Id(Long postId);

    @Query("select a.storageKey from Attachment a")
    List<String> findStorageKeys();

    boolean existsByStorageKey(String storageKey);

    @Query("""
            select a from Attachment a
            where a.post is null and a.createdAt <= :cutoff
                and not exists (select p.id from Post p where p.coverImage = a)
            order by a.createdAt, a.id
            """)
    List<Attachment> findOrphans(Instant cutoff);

    @Modifying
    @Query("""
            delete from Attachment a
            where a.id = :id and a.post is null and a.createdAt <= :cutoff
                and not exists (select p.id from Post p where p.coverImage = a)
            """)
    int deleteOrphan(String id, Instant cutoff);
}
