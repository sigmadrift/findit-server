package com.findit.server.domain.community;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;

public interface CommunityCommentRepository {

    Optional<CommunityComment> findById(String id);

    List<CommunityComment> findByPostIdOrderByCreatedAtAsc(String postId);

    /** 작성자별 최신순(내 댓글). */
    List<CommunityComment> findByAuthor(String authorId, Pageable pageable);

    CommunityComment save(CommunityComment comment);

    void deleteById(String id);
}
