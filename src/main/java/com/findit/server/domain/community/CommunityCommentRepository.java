package com.findit.server.domain.community;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;

public interface CommunityCommentRepository {

    Optional<CommunityComment> findById(String id);

    /** 댓글이 달린 글의 ID. 댓글을 영속성 컨텍스트에 올리지 않고 읽는다. */
    Optional<String> findPostId(String commentId);

    /** 글의 댓글. 뿌리 댓글은 작성순이고, 각 뿌리 바로 뒤에 그 답글이 작성순으로 온다. */
    List<CommunityComment> findThreads(String postId);

    /** 작성자별 최신순(내 댓글). */
    List<CommunityComment> findByAuthor(String authorId, Pageable pageable);

    CommunityComment save(CommunityComment comment);

    /** 댓글을 지운다. 그 답글과, 지워진 댓글들의 알림도 지워진다. */
    void deleteById(String id);
}
