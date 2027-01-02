package com.findit.server.infrastructure.persistence.community;

import com.findit.server.domain.community.CommunityPost;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface CommunityPostJpaRepository extends JpaRepository<CommunityPost, String> {

    @Query(value = "SELECT id FROM community WHERE id = :id FOR UPDATE", nativeQuery = true)
    Optional<String> lockById(@Param("id") String id);

    List<CommunityPost> findByHiddenAtIsNullOrderByCreatedAtDesc(Pageable pageable);

    // 페이지네이션: 전체 또는 태그별. 정렬은 Pageable 의 Sort 로.
    Page<CommunityPost> findByHiddenAtIsNull(Pageable pageable);

    Page<CommunityPost> findByTagAndHiddenAtIsNull(String tag, Pageable pageable);

    // 작성자별(내 글). 정렬은 Pageable 의 Sort 로.
    Page<CommunityPost> findByAuthorId(String authorId, Pageable pageable);

    @Query("SELECT c FROM CommunityPost c WHERE c.hiddenAt IS NULL AND ("
        + "LOWER(c.title) LIKE LOWER(CONCAT('%', :keyword, '%')) "
        + "OR LOWER(c.content) LIKE LOWER(CONCAT('%', :keyword, '%')) "
        + "OR LOWER(c.tag) LIKE LOWER(CONCAT('%', :keyword, '%'))) "
        + "ORDER BY c.createdAt DESC")
    List<CommunityPost> search(@Param("keyword") String keyword, Pageable pageable);
}
