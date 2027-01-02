package com.findit.server.domain.community;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;

public interface CommunityCommentRepository {

    Optional<CommunityComment> findById(String id);

    /** 댓글이 달린 글의 ID. 댓글을 영속성 컨텍스트에 올리지 않고 읽는다. */
    Optional<String> findPostId(String commentId);

    List<CommunityComment> findByPostIdOrderByCreatedAtAsc(String postId);

    /** 작성자별 최신순(내 댓글). */
    List<CommunityComment> findByAuthor(String authorId, Pageable pageable);

    CommunityComment save(CommunityComment comment);

    void deleteById(String id);
}
