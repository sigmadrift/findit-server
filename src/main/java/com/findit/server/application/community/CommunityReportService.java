package com.findit.server.application.community;

import com.findit.server.application.community.dto.ReportCreateRequest;
import com.findit.server.application.community.dto.ReportedTargetResponse;
import com.findit.server.config.ModerationProperties;
import com.findit.server.domain.community.CommunityComment;
import com.findit.server.domain.community.CommunityPost;
import com.findit.server.domain.community.ReportDecision;
import com.findit.server.domain.community.ReportStatus;
import com.findit.server.domain.community.ReportTarget;
import com.findit.server.domain.user.UserRepository;
import com.findit.server.domain.user.Viewer;
import com.findit.server.exception.ConflictException;
import com.findit.server.exception.InvalidRequestException;
import com.findit.server.exception.ResourceNotFoundException;
import com.findit.server.exception.UnauthorizedException;
import com.findit.server.infrastructure.persistence.community.CommunityReportRepository;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 글·댓글 신고와 자동 숨김, 관리자 판정. */
@Service
@RequiredArgsConstructor
public class CommunityReportService {

    private final LockedContent lockedContent;
    private final VisiblePosts visiblePosts;
    private final CommunityReportRepository reportRepository;
    private final UserRepository userRepository;
    private final ModerationProperties properties;

    @Transactional
    public void reportPost(Viewer viewer, String postId, ReportCreateRequest request) {
        String reporterId = requireReporter(viewer);
        CommunityPost post = lockedContent.post(postId);
        if (!post.isVisibleTo(viewer)) {
            throw new ResourceNotFoundException("CommunityPost", "id", postId);
        }
        if (post.isAuthor(reporterId)) {
            throw new InvalidRequestException("자기 글은 신고할 수 없습니다.");
        }
        submit(ReportTarget.of(post), reporterId, request);
    }

    @Transactional
    public void reportComment(Viewer viewer, String commentId, ReportCreateRequest request) {
        String reporterId = requireReporter(viewer);
        CommunityComment comment = lockedContent.comment(commentId);
        visiblePosts.require(comment.getPostId(), viewer);
        if (!comment.isVisibleTo(viewer)) {
            throw new ResourceNotFoundException("CommunityComment", "id", commentId);
        }
        if (comment.isAuthor(reporterId)) {
            throw new InvalidRequestException("자기 댓글은 신고할 수 없습니다.");
        }
        submit(ReportTarget.of(comment), reporterId, request);
    }

    @Transactional(readOnly = true)
    public Page<ReportedTargetResponse> list(Viewer viewer, ReportStatus status, int page, int size) {
        viewer.requireAdmin();
        return reportRepository.findTargets(status, PageRequest.of(page, size));
    }

    /** 대상의 신고를 모두 판정한다. 이미 판정한 대상을 다시 판정하면 나중 판정이 남는다. */
    @Transactional
    public void decide(Viewer viewer, ReportTarget.Type type, String targetId, ReportDecision decision) {
        viewer.requireAdmin();
        ReportTarget target = switch (type) {
            case POST -> ReportTarget.of(lockedContent.post(targetId));
            case COMMENT -> ReportTarget.of(lockedContent.comment(targetId));
        };
        if (!reportRepository.resolve(target, decision, LocalDateTime.now())) {
            throw new ResourceNotFoundException("신고된 적 없는 글이나 댓글입니다.");
        }
        switch (decision) {
            case KEEP -> reportRepository.unhide(target);
            case REMOVE -> lockedContent.remove(target);
        }
    }

    private void submit(ReportTarget target, String reporterId, ReportCreateRequest request) {
        LocalDateTime now = LocalDateTime.now();
        if (!reportRepository.add(target, reporterId, request.reason(), request.detail(), now)) {
            throw new ConflictException("이미 신고했습니다.");
        }
        if (reportRepository.countOpen(target) >= properties.autoHideReports()) {
            reportRepository.hide(target, now);
        }
    }

    /** 탈퇴해도 액세스 토큰은 만료 전까지 로그인에 쓰이므로 사용자가 아직 있는지 본다. */
    private String requireReporter(Viewer viewer) {
        String userId = viewer.requireUserId();
        if (userRepository.findById(userId).isEmpty()) {
            throw new UnauthorizedException("로그인이 필요합니다.");
        }
        return userId;
    }
}
