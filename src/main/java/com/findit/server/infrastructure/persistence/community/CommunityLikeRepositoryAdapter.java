package com.findit.server.infrastructure.persistence.community;

import com.findit.server.domain.community.CommunityLike;
import com.findit.server.domain.community.CommunityLikeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class CommunityLikeRepositoryAdapter implements CommunityLikeRepository {

    private final CommunityLikeJpaRepository jpaRepository;

    @Override
    public boolean existsByUserIdAndPostId(String userId, String postId) {
        return jpaRepository.existsByUserIdAndPostId(userId, postId);
    }

    @Override
    public long countByPostId(String postId) {
        return jpaRepository.countByPostId(postId);
    }

    @Override
    public CommunityLike save(CommunityLike like) {
        return jpaRepository.save(like);
    }

    @Override
    public void deleteByUserIdAndPostId(String userId, String postId) {
        jpaRepository.deleteByUserIdAndPostId(userId, postId);
    }
}
