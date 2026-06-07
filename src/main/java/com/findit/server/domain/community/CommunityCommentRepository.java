package com.findit.server.domain.community;

import java.util.List;
import java.util.Optional;

public interface CommunityCommentRepository {

    Optional<CommunityComment> findById(String id);

    List<CommunityComment> findByPostIdOrderByCreatedAtAsc(String postId);

    CommunityComment save(CommunityComment comment);

    void deleteById(String id);
}
