package com.findit.server.domain.community;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface CommunityPostRepository {

    Optional<CommunityPost> findById(String id);

    /** 트랜잭션이 끝날 때까지 글 행을 잠근다. 없는 글이면 아무 일도 하지 않는다. 글을 읽기 전에 부른다. */
    void lock(String id);

    /** 최근 글. 숨겨진 글은 뺀다. */
    List<CommunityPost> findRecent(Pageable pageable);

    /** 페이지 조회. tag 가 null/빈값이면 전체, 아니면 해당 태그만. 숨겨진 글은 뺀다. */
    Page<CommunityPost> findPage(String tag, Pageable pageable);

    /** 작성자별 페이지 조회(내 글). 숨겨진 글도 준다. */
    Page<CommunityPost> findByAuthor(String authorId, Pageable pageable);

    /** 검색. 숨겨진 글은 뺀다. */
    List<CommunityPost> search(String keyword, Pageable pageable);

    CommunityPost save(CommunityPost post);

    void deleteById(String id);
}
