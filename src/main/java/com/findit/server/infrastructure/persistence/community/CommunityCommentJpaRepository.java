package com.findit.server.infrastructure.persistence.community;

import com.findit.server.domain.community.CommunityComment;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface CommunityCommentJpaRepository extends JpaRepository<CommunityComment, String> {

    List<CommunityComment> findByPostIdOrderByCreatedAtAsc(String postId);

    List<CommunityComment> findByAuthorIdOrderByCreatedAtDesc(String authorId, Pageable pageable);
}
