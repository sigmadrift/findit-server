package com.findit.server.infrastructure.persistence.community;

import com.findit.server.domain.community.CommunityComment;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface CommunityCommentJpaRepository extends JpaRepository<CommunityComment, String> {

    @Query("SELECT c.postId FROM CommunityComment c WHERE c.id = :id")
    Optional<String> findPostIdById(@Param("id") String id);

    @Query("SELECT c FROM CommunityComment c LEFT JOIN FETCH c.parent p WHERE c.postId = :postId "
        + "ORDER BY COALESCE(p.createdAt, c.createdAt), COALESCE(p.id, c.id), "
        + "CASE WHEN p.id IS NULL THEN 0 ELSE 1 END, c.createdAt, c.id")
    List<CommunityComment> findThreads(@Param("postId") String postId);

    List<CommunityComment> findByAuthorIdOrderByCreatedAtDesc(String authorId, Pageable pageable);
}
