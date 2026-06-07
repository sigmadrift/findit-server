package com.findit.server.domain.community;

public interface CommunityLikeRepository {

    boolean existsByUserIdAndPostId(String userId, String postId);

    long countByPostId(String postId);

    CommunityLike save(CommunityLike like);

    void deleteByUserIdAndPostId(String userId, String postId);
}
