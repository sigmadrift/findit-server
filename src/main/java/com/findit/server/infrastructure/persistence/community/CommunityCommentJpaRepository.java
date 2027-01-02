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

    List<CommunityComment> findByPostIdOrderByCreatedAtAsc(String postId);

    List<CommunityComment> findByAuthorIdOrderByCreatedAtDesc(String authorId, Pageable pageable);
}
