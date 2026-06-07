package com.findit.server.domain.community;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface CommunityPostRepository {

    Optional<CommunityPost> findById(String id);

    List<CommunityPost> findRecent(Pageable pageable);

    /** 페이지 조회. tag 가 null/빈값이면 전체, 아니면 해당 태그만. */
    Page<CommunityPost> findPage(String tag, Pageable pageable);

    /** 작성자별 페이지 조회(내 글). */
    Page<CommunityPost> findByAuthor(String authorId, Pageable pageable);

    List<CommunityPost> search(String keyword, Pageable pageable);

    CommunityPost save(CommunityPost post);

    void deleteById(String id);
}
