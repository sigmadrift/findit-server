package com.findit.server.application.community;

import com.findit.server.application.community.dto.CommentCreateRequest;
import com.findit.server.application.community.dto.CommentResponse;
import com.findit.server.application.community.dto.MyCommentResponse;
import com.findit.server.application.profile.ProfileApplicationService;
import com.findit.server.domain.community.CommunityComment;
import com.findit.server.domain.community.CommunityCommentRepository;
import com.findit.server.domain.community.CommunityPost;
import com.findit.server.domain.community.CommunityPostRepository;
import com.findit.server.exception.ForbiddenException;
import com.findit.server.exception.ResourceNotFoundException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CommunityCommentApplicationService {

    private final CommunityCommentRepository commentRepository;
    private final CommunityPostRepository postRepository;
    private final ProfileApplicationService profileService;

    @Transactional(readOnly = true)
    public List<CommentResponse> getByPost(String postId) {
        ensurePostExists(postId);
        return commentRepository.findByPostIdOrderByCreatedAtAsc(postId).stream()
            .map(CommentResponse::fromEntity)
            .toList();
    }

    /** 내가 쓴 댓글(최신순, 원문 제목 포함). 최대 200개. */
    @Transactional(readOnly = true)
    public List<MyCommentResponse> getMyComments(String authorId) {
        List<CommunityComment> comments =
            commentRepository.findByAuthor(authorId, PageRequest.of(0, 200));
        Map<String, String> titleCache = new HashMap<>();
        return comments.stream()
            .map(c -> new MyCommentResponse(
                c.getId(),
                c.getPostId(),
                titleCache.computeIfAbsent(c.getPostId(), pid -> postRepository.findById(pid)
                    .map(CommunityPost::getTitle).orElse("(삭제된 글)")),
                c.getContent(),
                c.getCreatedAt()))
            .toList();
    }

    @Transactional
    public CommentResponse create(String authorId, String postId, CommentCreateRequest request) {
        ensurePostExists(postId);
        CommunityComment comment = CommunityComment.create(
            postId, request.content(), authorId, profileService.requireNickname(authorId));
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
