package com.findit.server.application.community;

import com.findit.server.domain.community.CommunityPost;
import com.findit.server.domain.community.CommunityPostRepository;
import com.findit.server.domain.user.Viewer;
import com.findit.server.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** 보는 사람에게 보이는 글을 읽는다. 숨겨진 글은 작성자와 관리자가 아니면 없는 글과 같은 404 다. */
@Component
@RequiredArgsConstructor
public class VisiblePosts {

    private final CommunityPostRepository postRepository;

    public CommunityPost require(String postId, Viewer viewer) {
        return postRepository.findById(postId)
            .filter(post -> post.isVisibleTo(viewer))
            .orElseThrow(() -> new ResourceNotFoundException("CommunityPost", "id", postId));
    }
}
