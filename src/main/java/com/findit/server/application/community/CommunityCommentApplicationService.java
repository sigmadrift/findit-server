package com.findit.server.application.community;

import com.findit.server.application.community.dto.CommentCreateRequest;
import com.findit.server.application.community.dto.CommentResponse;
import com.findit.server.application.community.dto.MyCommentResponse;
import com.findit.server.application.profile.ProfileApplicationService;
import com.findit.server.domain.community.CommunityComment;
import com.findit.server.domain.community.CommunityCommentRepository;
import com.findit.server.domain.community.CommunityPost;
import com.findit.server.domain.community.CommunityPostRepository;
import com.findit.server.domain.community.ReportTarget;
import com.findit.server.domain.user.Viewer;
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
    private final VisiblePosts visiblePosts;
    private final LockedContent lockedContent;

    @Transactional(readOnly = true)
    public List<CommentResponse> getByPost(String postId, Viewer viewer) {
        CommunityPost post = visiblePosts.require(postId, viewer);
        return commentRepository.findThreads(postId).stream()
            .filter(comment -> comment.isVisibleTo(viewer))
            .map(comment -> CommentResponse.of(comment, post, viewer))
            .toList();
    }

    /** 내가 쓴 댓글(최신순, 원문 제목 포함). 최대 200개. 내가 볼 수 없게 숨겨진 글의 제목은 주지 않는다. */
    @Transactional(readOnly = true)
    public List<MyCommentResponse> getMyComments(Viewer viewer) {
        List<CommunityComment> comments =
            commentRepository.findByAuthor(viewer.requireUserId(), PageRequest.of(0, 200));
        Map<String, String> titleCache = new HashMap<>();
        return comments.stream()
            .map(c -> new MyCommentResponse(
                c.getId(),
                c.getPostId(),
                titleCache.computeIfAbsent(c.getPostId(), pid -> postRepository.findById(pid)
                    .map(post -> post.isVisibleTo(viewer) ? post.getTitle() : "(숨겨진 글)").orElse("(삭제된 글)")),
                c.getContent(),
                c.getCreatedAt()))
            .toList();
    }

    @Transactional
    public CommentResponse create(Viewer viewer, String postId, CommentCreateRequest request) {
        String authorId = viewer.requireUserId();
        lockedContent.post(postId);
        CommunityPost post = visiblePosts.require(postId, viewer);
        CommunityComment replyTo = request.parentId() == null ? null : requireRepliable(request.parentId());
        CommunityComment comment = CommunityComment.create(
            postId, replyTo, request.content(), authorId, profileService.requireNickname(authorId), request.secret());
        return CommentResponse.of(commentRepository.save(comment), post, viewer);
    }

    @Transactional
    public void delete(String userId, String commentId) {
        CommunityComment comment = lockedContent.comment(commentId);
        if (!comment.isAuthor(userId)) {
            throw new ForbiddenException("본인이 작성한 댓글만 삭제할 수 있습니다.");
        }
        lockedContent.remove(ReportTarget.of(comment));
    }

    /** 숨겨진 댓글에는 그것을 볼 수 있는 작성자와 관리자도 답할 수 없다. */
    private CommunityComment requireRepliable(String commentId) {
        return commentRepository.findById(commentId)
            .filter(comment -> comment.isVisibleTo(Viewer.GUEST))
            .orElseThrow(() -> new ResourceNotFoundException("CommunityComment", "id", commentId));
    }
}
