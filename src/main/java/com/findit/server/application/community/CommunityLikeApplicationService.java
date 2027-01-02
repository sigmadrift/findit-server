package com.findit.server.application.community;

import com.findit.server.application.community.dto.LikeResponse;
import com.findit.server.domain.community.CommunityLike;
import com.findit.server.domain.community.CommunityLikeRepository;
import com.findit.server.domain.user.Viewer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CommunityLikeApplicationService {

    private final CommunityLikeRepository likeRepository;
    private final VisiblePosts visiblePosts;

    /** 좋아요(멱등). 이미 눌렀으면 그대로. */
    @Transactional
    public LikeResponse like(Viewer viewer, String postId) {
        String userId = viewer.requireUserId();
        visiblePosts.require(postId, viewer);
        if (!likeRepository.existsByUserIdAndPostId(userId, postId)) {
            likeRepository.save(CommunityLike.create(userId, postId));
        }
        return new LikeResponse(true, likeRepository.countByPostId(postId));
    }

    /** 좋아요 취소(멱등). */
    @Transactional
    public LikeResponse unlike(Viewer viewer, String postId) {
        String userId = viewer.requireUserId();
        visiblePosts.require(postId, viewer);
        likeRepository.deleteByUserIdAndPostId(userId, postId);
        return new LikeResponse(false, likeRepository.countByPostId(postId));
    }
}
