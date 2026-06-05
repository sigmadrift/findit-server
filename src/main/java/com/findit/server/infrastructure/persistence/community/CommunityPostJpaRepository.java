package com.findit.server.infrastructure.persistence.community;

import com.findit.server.domain.community.CommunityPost;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface CommunityPostJpaRepository extends JpaRepository<CommunityPost, String> {

    List<CommunityPost> findAllByOrderByCreatedAtDesc(Pageable pageable);

    @Query("SELECT c FROM CommunityPost c WHERE "
        + "LOWER(c.title) LIKE LOWER(CONCAT('%', :keyword, '%')) "
        + "OR LOWER(c.content) LIKE LOWER(CONCAT('%', :keyword, '%')) "
        + "OR LOWER(c.tag) LIKE LOWER(CONCAT('%', :keyword, '%')) "
        + "ORDER BY c.createdAt DESC")
    List<CommunityPost> search(@Param("keyword") String keyword, Pageable pageable);
}
