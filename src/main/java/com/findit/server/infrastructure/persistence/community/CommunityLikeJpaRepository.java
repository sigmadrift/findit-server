package com.findit.server.infrastructure.persistence.community;

import com.findit.server.domain.community.CommunityLike;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public interface CommunityLikeJpaRepository extends JpaRepository<CommunityLike, String> {

    boolean existsByUserIdAndPostId(String userId, String postId);

    long countByPostId(String postId);

    @Transactional
    void deleteByUserIdAndPostId(String userId, String postId);
}
