package com.findit.server.application.community;

import com.findit.server.application.community.dto.CommentCreateRequest;
import com.findit.server.application.community.dto.CommentResponse;
import com.findit.server.domain.community.CommunityComment;
import com.findit.server.domain.community.CommunityCommentRepository;
import com.findit.server.domain.community.CommunityPostRepository;
import com.findit.server.exception.ForbiddenException;
import com.findit.server.exception.ResourceNotFoundException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CommunityCommentApplicationService {

    private final CommunityCommentRepository commentRepository;
    private final CommunityPostRepository postRepository;

    @Transactional(readOnly = true)
    public List<CommentResponse> getByPost(String postId) {
        ensurePostExists(postId);
        return commentRepository.findByPostIdOrderByCreatedAtAsc(postId).stream()
            .map(CommentResponse::fromEntity)
            .toList();
    }

    @Transactional
    public CommentResponse create(String authorId, String postId, CommentCreateRequest request) {
        ensurePostExists(postId);
        CommunityComment comment = CommunityComment.create(
            postId, request.content(), authorId, request.authorNickname());
        return CommentResponse.fromEntity(commentRepository.save(comment));
    }

    @Transactional
    public void delete(String userId, String commentId) {
        CommunityComment comment = commentRepository.findById(commentId)
            .orElseThrow(() -> new ResourceNotFoundException("CommunityComment", "id", commentId));
        if (!comment.isAuthor(userId)) {
            throw new ForbiddenException("본인이 작성한 댓글만 삭제할 수 있습니다.");
        }
        commentRepository.deleteById(commentId);
    }

    private void ensurePostExists(String postId) {
        if (postRepository.findById(postId).isEmpty()) {
            throw new ResourceNotFoundException("CommunityPost", "id", postId);
        }
    }
}
